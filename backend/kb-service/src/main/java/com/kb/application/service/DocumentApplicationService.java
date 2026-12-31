package com.kb.application.service;

import com.kb.domain.document.Document;
import com.kb.domain.document.DocumentFile;
import com.kb.domain.document.DocumentIndexCleaner;
import com.kb.domain.document.DocumentPage;
import com.kb.domain.document.DocumentProcessingDispatcher;
import com.kb.domain.document.DocumentRepository;
import com.kb.domain.document.DocumentStatus;
import com.kb.domain.document.DocumentSummary;
import com.kb.domain.document.DocumentTypeRegistry;
import com.kb.domain.document.DocumentVisibility;
import com.kb.domain.document.IndexDeleteFailureRepository;
import com.kb.domain.document.IndexTarget;
import com.kb.domain.document.KnowledgeCacheInvalidator;
import com.kb.domain.rag.VectorStoreService;
import com.kb.infrastructure.common.BusinessException;
import com.kb.infrastructure.common.ErrorCode;
import com.kb.infrastructure.metrics.BusinessMetrics;
import com.kb.infrastructure.rag.graph.KnowledgeGraphService;
import com.kb.infrastructure.security.SecurityFrameworkUtils;
import com.laoliu.auth.policy.RolePolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * 文档生命周期管理的应用服务.
 * <p>
 * 编排文档上传流程：
 * 本地磁盘 → MySQL → RabbitMQ（事务提交后）→ 异步处理
 * </p>
 * @author forever-king
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentApplicationService implements IDocumentApplicationService {

    /** 默认页码（0 基） */
    private static final int DEFAULT_PAGE = 0;
    /** 默认每页条数 */
    private static final int DEFAULT_SIZE = 20;
    /** 每页最大条数，防止一次拉取全表 */
    private static final int MAX_SIZE = 100;
    /** 外部存储清理（向量/索引/文件）的最大尝试次数（含首次） */
    private static final int CLEANUP_MAX_ATTEMPTS = 3;
    /** 清理重试退避（毫秒），随尝试次数倍增 */
    private static final long CLEANUP_BACKOFF_MS = 200L;

    /** 业务侧单文件上限（50MB，与容器/网关限制对齐） */
    private static final long MAX_UPLOAD_BYTES = 50L * 1024 * 1024;

    /** 展示标题长度上限 */
    private static final int TITLE_MAX_LENGTH = 200;

    /** 文档仓库接口 */
    private final DocumentRepository documentRepository;

    /** 消息队列生产者，触发异步文档处理（南向端口） */
    private final DocumentProcessingDispatcher documentDispatcher;

    /** 向量存储服务，用于删除文档时清理向量 */
    private final VectorStoreService vectorStore;

    /** 全文索引删除端口（ES 实现），用于删除文档时清理索引 */
    private final DocumentIndexCleaner indexCleaner;

    /** 业务指标收集器 */
    private final BusinessMetrics metrics;

    /** 文件类型解析器注册表端口（上传校验判据唯一源） */
    private final DocumentTypeRegistry documentTypeRegistry;

    /** 知识变更后联动淘汰问答缓存端口 */
    private final KnowledgeCacheInvalidator cacheInvalidator;

    /** 内存知识图谱：删除/重处理文档时摘除实体与边归属 */
    private final KnowledgeGraphService knowledgeGraphService;

    /** 外部索引删除失败对账仓储：最终失败落库，由补偿任务重试 */
    private final IndexDeleteFailureRepository indexDeleteFailureRepository;

    /** 本地文件存储目录 */
    @Value("${app.file-storage-path:./file}")
    private String fileStoragePath;

    /**
     * 上传文档并触发异步处理.
     * <p>
     * 顺序：先落盘 → 再写 DB（事务）→ 事务提交后才发 MQ.
     * 落盘之后任一步失败都补偿删除本地文件，避免无主文件；
     * MQ 在提交后发送，避免消费者在旧事务未提交时查不到文档行.
     *
     * @param file 上传的 multipart 文件
     * @return 已保存的文档对象（含 ID 与实际可见范围）
     */
    @Override
    @Transactional
    public Document uploadDocument(MultipartFile file) {
        return uploadDocument(file, DocumentVisibility.PUBLIC.name());
    }

    @Override
    @Transactional
    public Document uploadDocument(MultipartFile file, String visibility) {
        DocumentVisibility documentVisibility = resolveUploadVisibility(visibility);
        String originalFilename = file.getOriginalFilename();
        // 原始文件名仅用于展示标题前脱敏（去 HTML 标签/控制字符/截断），
        // 防止 XSS/显示注入；扩展名解析与安全性校验用端口唯一实现
        String title = sanitizeTitle(originalFilename);
        // 扩展名提取收敛到端口唯一实现，应用层不再各持一份副本
        String fileType = documentTypeRegistry.extractFileType(originalFilename);

        // 1. 文件类型校验：以解析器注册表（南向端口）为准（有解析器才能处理），
        //    避免"上传时白名单放行、异步处理时才报不支持"的错位.
        if (!documentTypeRegistry.supports(fileType)) {
            String supported = String.join(" / ", documentTypeRegistry.supportedExtensions());
            throw new BusinessException.DocumentException(
                    ErrorCode.DOCUMENT_UNSUPPORTED_TYPE,
                    fileType + "（当前支持：" + supported + "）");
        }

        // 业务侧二次大小校验（与容器/网关限制对齐，兜底绕过直连场景）
        if (file.getSize() > MAX_UPLOAD_BYTES) {
            throw new BusinessException.DocumentException(
                    ErrorCode.DOCUMENT_TOO_LARGE,
                    "文件大小 " + file.getSize() + " 字节超过上限 " + MAX_UPLOAD_BYTES);
        }

        // 2. 安全文件名：仅 UUID + 合法扩展名，避免路径穿越/任意文件写入
        String fileName = UUID.randomUUID() + "." + fileType;
        String localPath = saveToLocal(file, fileName);

        // 3. 元信息落库 + 提交后投递 MQ；落盘之后的任何失败都必须回删文件
        try {
            Document doc = Document.builder()
                    .title(title)
                    .fileType(fileType)
                    .fileSize(file.getSize())
                    .filePath(localPath)
                    .status(DocumentStatus.UPLOADED)
                    .ownerId(SecurityFrameworkUtils.getLoginUserId())
                    .visibility(documentVisibility)
                    .chunkCount(0)
                    .build();
            Document saved = documentRepository.save(doc);
            Long documentId = saved.getId();

            // 事务提交后再发消息：消费者按 id 回查 DB，提交前发送可能查不到行，
            // 也可能在事务回滚后白白触发一次失败消费
            afterCommit(() -> sendProcessingMessageWithRetry(documentId));

            log.info("Document uploaded: id={}, name={}, type={}, size={}",
                    documentId, originalFilename, fileType, file.getSize());

            metrics.recordDocumentUpload();
            return saved;
        } catch (RuntimeException e) {
            // DB 落库失败（或注册回调等意外）：事务将随异常回滚，主动清理已落盘文件
            log.warn("文档元信息落库失败，补偿删除已上传文件: path={}", localPath, e);
            deleteLocalFileQuietly(localPath);
            throw e;
        }
    }

    /**
     * 按 ID 获取文档（仅本人可访问）
     */
    @Override
    public Document getDocument(Long id) {
        return getOwnedDocument(id);
    }

    /**
     * 统一分页查询文档：标题关键词、状态与可见范围筛选全部下推 SQL.
     * <p>
     * 管理员看全量，非管理员（教师我的文档页）仅返回本人上传的文档；取不到身份时返回空页，
     * 绝不退化成全量可见.
     */
    @Override
    public DocumentPage listDocuments(String keyword, String status, String visibility,
                                      int page, int size) {
        int normalizedPage = normalizePage(page);
        int normalizedSize = normalizeSize(size);
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        boolean admin = isAdmin();
        if (!admin && userId == null) {
            return DocumentPage.builder()
                    .records(List.of()).total(0).page(normalizedPage).size(normalizedSize).build();
        }

        List<DocumentStatus> statuses = parseStatuses(status);
        DocumentVisibility documentVisibility = parseVisibilityFilter(visibility);
        return documentRepository.findPage(keyword, statuses, documentVisibility,
                userId, admin, normalizedPage, normalizedSize);
    }

    @Override
    public DocumentSummary getDocumentSummary() {
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        boolean admin = isAdmin();
        if (!admin && userId == null) {
            return DocumentSummary.builder().build();
        }
        return documentRepository.summary(userId, admin);
    }

    /**
     * 解析上传可见范围：管理员默认 PUBLIC 且可选 PUBLIC/STUDENT/TEACHER（兼容 PRIVATE）；
     * 教师固定仅可上传 PRIVATE（不传 visibility 时自动落为 PRIVATE），显式传非 PRIVATE 直接拒绝.
     */
    private DocumentVisibility resolveUploadVisibility(String visibility) {
        boolean admin = isAdmin();
        var loginUser = SecurityFrameworkUtils.getLoginUser();
        boolean teacher = loginUser != null
                && loginUser.getRole() != null
                && loginUser.getRole() == RolePolicy.TEACHER.getCode();
        if (!admin && !teacher) {
            throw new BusinessException.DocumentException(ErrorCode.DOCUMENT_UPLOAD_FORBIDDEN);
        }
        if (teacher) {
            if (visibility == null || visibility.isBlank()) {
                return DocumentVisibility.PRIVATE;
            }
            DocumentVisibility parsed = DocumentVisibility.parseOrNull(visibility);
            if (parsed == null) {
                throw new BusinessException.DocumentException(
                        ErrorCode.DOCUMENT_INVALID_VISIBILITY, visibility);
            }
            if (parsed != DocumentVisibility.PRIVATE) {
                throw new BusinessException.DocumentException(
                        ErrorCode.DOCUMENT_TEACHER_UPLOAD_ONLY_PRIVATE);
            }
            return DocumentVisibility.PRIVATE;
        }
        DocumentVisibility documentVisibility = DocumentVisibility.parseOrNull(visibility);
        if (documentVisibility == null) {
            throw new BusinessException.DocumentException(
                    ErrorCode.DOCUMENT_INVALID_VISIBILITY, visibility);
        }
        return documentVisibility;
    }

    /** 解析状态筛选参数：PROCESSING 映射为全部中间态，空值表示不限 */
    private List<DocumentStatus> parseStatuses(String status) {
        if (status == null || status.isBlank()) {
            return List.of();
        }
        if ("PROCESSING".equalsIgnoreCase(status.trim())) {
            return List.of(DocumentStatus.UPLOADED, DocumentStatus.PARSING,
                    DocumentStatus.CHUNKING, DocumentStatus.EMBEDDING);
        }
        try {
            return List.of(DocumentStatus.valueOf(status.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            throw new BusinessException.DocumentException(
                    ErrorCode.DOCUMENT_INVALID_STATUS, status);
        }
    }

    /** 解析可见范围筛选参数：空值表示不限，非法值抛 400 */
    private DocumentVisibility parseVisibilityFilter(String visibility) {
        if (visibility == null || visibility.isBlank()) {
            return null;
        }
        DocumentVisibility parsed = DocumentVisibility.parseOrNull(visibility);
        if (parsed == null) {
            throw new BusinessException.DocumentException(
                    ErrorCode.DOCUMENT_INVALID_VISIBILITY, visibility);
        }
        return parsed;
    }

    /** 当前登录用户是否为管理员（角色判定统一走 common-auth RolePolicy） */
    private boolean isAdmin() {
        var loginUser = SecurityFrameworkUtils.getLoginUser();
        return loginUser != null && loginUser.isAdmin();
    }

    /**
     * 删除文档及所有关联数据（MySQL + Qdrant 向量 + ES 索引 + 本地文件）.
     * 权限：文档 owner 本人，或 ADMIN（违规内容治理）.
     * <p>
     * 顺序为"先删 DB（事务提交）→ 再清外部存储"：
     * 外部调用不再参与数据库事务，杜绝"存储已清、DB 回滚"造成的孤儿文档；
     * 向量/索引删除带有限重试，最终失败记 ERROR 并计入文档失败指标，不再静默吞掉.
     */
    @Override
    @Transactional
    public void deleteDocument(Long id) {
        Document doc = getOwnedOrAdminDocument(id);

        // 1. 先删 DB（文档 + 分块级联），事务可能回滚，回滚时外部存储一律不动
        documentRepository.delete(id);

        // 2. 事务成功提交后清理向量、索引与本地文件
        String filePath = doc.getFilePath();
        afterCommit(() -> {
            cleanupExternalStores(id, filePath);
            // 文档内容已从知识库移除：淘汰两级问答缓存，
            // 否则精确 1h / 语义 24h 内仍会返回引用该文档的旧答案
            cacheInvalidator.evictAllQaCaches("文档删除 documentId=" + id);
        });

        log.info("Document DB record deleted, external cleanup scheduled after commit: id={}", id);
    }

    /**
     * 获取文档处理状态.
     */
    @Override
    public DocumentStatus getDocumentStatus(Long id) {
        return getOwnedDocument(id).getStatus();
    }

    @Override
    public DocumentFile getDocumentFile(Long id) {
        Document doc = getOwnedDocument(id);
        if (doc.getFilePath() == null || doc.getFilePath().isBlank()) {
            throw new BusinessException.DocumentException(
                    ErrorCode.DOCUMENT_NOT_FOUND, "原始文件不存在: id=" + id);
        }
        try {
            Path root = resolveStorageRoot().toRealPath();
            Path realPath = Paths.get(doc.getFilePath()).toRealPath();
            // 防路径穿越与符号链接逃逸：只允许下载落在配置存储目录内的常规文件
            if (!realPath.startsWith(root) || !Files.isRegularFile(realPath)) {
                throw new BusinessException.DocumentException(
                        ErrorCode.DOCUMENT_NOT_FOUND, "原始文件不存在或路径非法: id=" + id);
            }
            String filename = doc.getTitle() == null || doc.getTitle().isBlank()
                    ? "document-" + id
                            + (doc.getFileType() == null || doc.getFileType().isBlank()
                                    ? "" : "." + doc.getFileType())
                    : doc.getTitle();
            return new DocumentFile(filename, realPath);
        } catch (IOException e) {
            throw new BusinessException.DocumentException(
                    ErrorCode.DOCUMENT_NOT_FOUND, "原始文件不存在: id=" + id);
        }
    }

    // ==================== 内部辅助 ====================

    /**
     * 文件名用于展示前的脱敏——去 HTML 标签与控制字符、去首尾空白、限长.
     * 防止把原始文件名中的脚本/超长内容直接落库并在前端渲染.
     */
    private String sanitizeTitle(String name) {
        if (name == null || name.isBlank()) {
            return "未命名文档";
        }
        String clean = name.replaceAll("<[^>]*>", "")
                .replaceAll("\\p{Cntrl}", " ")
                .trim()
                .replaceAll("\\s+", " ");
        if (clean.isEmpty()) {
            return "未命名文档";
        }
        return clean.length() > TITLE_MAX_LENGTH
                ? clean.substring(0, TITLE_MAX_LENGTH) : clean;
    }

    /**
     * 事务提交后执行；若当前没有活动事务（如纯单测/非事务调用方），则立即执行.
     */
    private void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    /**
     * 清理文档的外部存储数据：向量索引 → ES 索引 → 本地文件.
     * 每项独立、带有限重试；单项最终失败不阻断其余清理，
     * 但必须以 ERROR 日志 + 失败指标暴露，供运维对账，绝不静默吞异常.
     */
    private void cleanupExternalStores(Long id, String filePath) {
        boolean vectorOk = runWithRetry("Qdrant 向量删除", IndexTarget.QDRANT, id,
                () -> vectorStore.deleteByDocumentId(String.valueOf(id)));
        boolean esOk = runWithRetry("ES 索引删除", IndexTarget.ELASTICSEARCH, id,
                () -> indexCleaner.deleteByDocumentId(String.valueOf(id)));
        // 内存知识图谱摘除：纯内存操作、无外部故障面，best-effort 即可
        try {
            knowledgeGraphService.deleteByDocument(id);
        } catch (Exception e) {
            log.warn("知识图谱归属清理失败（内存态，重启即清空）: id={}", id, e);
        }
        boolean fileOk = true;
        if (filePath != null && !filePath.isBlank()) {
            fileOk = runWithRetry("本地文件删除", null, id, () -> deleteLocalFileOrThrow(filePath));
        }
        if (!vectorOk || !esOk || !fileOk) {
            metrics.recordDocumentFailure();
            log.error("文档外部存储清理存在失败项，需人工/对账任务核查：id={}, vectorOk={}, esOk={}, fileOk={}",
                    id, vectorOk, esOk, fileOk);
        } else {
            log.info("Document fully deleted including external stores: id={}", id);
        }
    }

    /**
     * 有限次重试执行外部清理动作，异常退避后重试；达到上限返回 false（不抛出，
     * 因为事务已经提交，抛出无法改变结果，调用方负责记录与告警）.
     */
    private boolean runWithRetry(String actionName, IndexTarget target, Long documentId, Runnable action) {
        for (int attempt = 1; attempt <= CLEANUP_MAX_ATTEMPTS; attempt++) {
            try {
                action.run();
                return true;
            } catch (Exception e) {
                if (attempt >= CLEANUP_MAX_ATTEMPTS) {
                    log.error("{}在 {} 次尝试后仍失败: documentId={}",
                            actionName, CLEANUP_MAX_ATTEMPTS, documentId, e);
                    // 外部索引（Qdrant/ES）最终失败必须落对账表并计失败指标，
                    // 由 IndexDeleteFailureReclaimer 定时补偿，杜绝孤儿向量/索引长期残留.
                    // target 为 null 表示本地文件等非索引项，无对账表，仅走日志与失败指标.
                    if (target != null) {
                        String reason = e.getClass().getSimpleName() + ": " + e.getMessage();
                        indexDeleteFailureRepository.recordOrIncrement(documentId, target, reason);
                        metrics.recordIndexCleanupFailure(target.name());
                    }
                    return false;
                }
                log.warn("{}第 {} 次尝试失败，将重试: documentId={}",
                        actionName, attempt, documentId, e);
                try {
                    Thread.sleep(CLEANUP_BACKOFF_MS * attempt);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    log.error("{}等待重试时被中断: documentId={}", actionName, documentId, ie);
                    return false;
                }
            }
        }
        return false;
    }

    /**
     * 事务提交后投递文档处理消息，带有限重试；最终失败计入失败指标
     * （文档停留在 UPLOADED 状态，可由运维/对账任务重新投递）.
     */
    private void sendProcessingMessageWithRetry(Long documentId) {
        boolean sent = runWithRetry("文档处理 MQ 投递", null, documentId,
                () -> documentDispatcher.send(documentId));
        if (!sent) {
            metrics.recordDocumentFailure();
        }
    }

    private int normalizePage(int page) {
        return Math.max(page, DEFAULT_PAGE);
    }

    private int normalizeSize(int size) {
        if (size <= 0) {
            return DEFAULT_SIZE;
        }
        return Math.min(size, MAX_SIZE);
    }

    /**
     * 获取并校验文档可读/可下载性：仅文档 owner 本人或 ADMIN 可读，否则视为不存在（避免枚举）.
     */
    private Document getOwnedDocument(Long id) {
        Document doc = documentRepository.findById(id)
                .orElseThrow(() -> new BusinessException.DocumentException(
                        ErrorCode.DOCUMENT_NOT_FOUND, "id=" + id));
        if (!isAdmin() && !isOwner(doc, SecurityFrameworkUtils.getLoginUserId())) {
            throw new BusinessException.DocumentException(
                    ErrorCode.DOCUMENT_NOT_FOUND, "id=" + id);
        }
        return doc;
    }

    /**
     * 删除场景的归属校验：文档 owner 本人或 ADMIN 可访问，否则视为不存在.
     * 非属主统一抛 NOT_FOUND 而非 FORBIDDEN，避免文档存在性被枚举.
     */
    private Document getOwnedOrAdminDocument(Long id) {
        Document doc = documentRepository.findById(id)
                .orElseThrow(() -> new BusinessException.DocumentException(
                        ErrorCode.DOCUMENT_NOT_FOUND, "id=" + id));
        var loginUser = SecurityFrameworkUtils.getLoginUser();
        Long currentUserId = loginUser != null ? loginUser.getId() : null;
        boolean isAdmin = loginUser != null && loginUser.isAdmin();
        if (isAdmin || isOwner(doc, currentUserId)) {
            return doc;
        }
        throw new BusinessException.DocumentException(
                ErrorCode.DOCUMENT_NOT_FOUND, "id=" + id);
    }

    private boolean isOwner(Document doc, Long currentUserId) {
        return currentUserId != null && currentUserId.equals(doc.getOwnerId());
    }

    /** 统一解析文件存储根目录（相对路径按工作目录解析） */
    private Path resolveStorageRoot() {
        Path dir = Paths.get(fileStoragePath);
        if (!dir.isAbsolute()) {
            dir = Paths.get(System.getProperty("user.dir")).resolve(dir);
        }
        return dir.toAbsolutePath().normalize();
    }

    /** 保存上传文件到本地 file 目录 */
    private String saveToLocal(MultipartFile file, String fileName) {
        try {
            Path dir = resolveStorageRoot();
            if (!Files.exists(dir)) {
                Files.createDirectories(dir);
            }
            Path targetPath = dir.resolve(fileName);
            file.transferTo(targetPath.toFile());
            log.info("File saved locally: {}", targetPath.toAbsolutePath());
            return targetPath.toAbsolutePath().toString();
        } catch (IOException e) {
            throw new RuntimeException("Failed to save file to local storage", e);
        }
    }

    /** 删除本地文件，失败抛异常（供重试逻辑感知） */
    private void deleteLocalFileOrThrow(String filePath) {
        try {
            Files.deleteIfExists(Paths.get(filePath));
            log.info("Local file deleted: {}", filePath);
        } catch (IOException e) {
            throw new RuntimeException("Failed to delete local file: " + filePath, e);
        }
    }

    /** 补偿性删除本地文件（上传失败回滚场景），仅记录日志，不再向外抛 */
    private void deleteLocalFileQuietly(String filePath) {
        if (filePath == null) {
            return;
        }
        try {
            Files.deleteIfExists(Paths.get(filePath));
        } catch (IOException e) {
            log.error("上传失败后补偿删除本地文件仍失败，可能残留无主文件: {}", filePath, e);
        }
    }
}
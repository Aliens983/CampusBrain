package com.kb.application.service;

import com.kb.domain.document.Document;
import com.kb.domain.document.DocumentFile;
import com.kb.domain.document.DocumentPage;
import com.kb.domain.document.DocumentStatus;
import com.kb.domain.document.DocumentSummary;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文档管理应用服务接口
 * @author forever-king
 */
public interface IDocumentApplicationService {

    Document uploadDocument(MultipartFile file);

    /**
     * 上传文档并指定可见范围（PUBLIC/STUDENT/TEACHER/PRIVATE）.
     *
     * @param file       上传文件
     * @param visibility 可见范围；管理员空值默认 PUBLIC，教师空值强制 PRIVATE，其他角色禁止上传
     * @return 已保存的文档对象（含文档 ID 与实际生效的可见范围，供调用方直接返回，避免提交后二次查库）
     */
    Document uploadDocument(MultipartFile file, String visibility);

    Document getDocument(Long id);

    /**
     * 校验文档可见性与本地原文件路径安全性，返回真实路径与下载文件名.
     *
     * @param id 文档 ID
     * @return 已校验路径的文档原文件信息
     */
    DocumentFile getDocumentFile(Long id);

    /**
     * 按当前用户可见范围统计文档状态分布.
     */
    DocumentSummary getDocumentSummary();

    /**
     * 统一分页查询当前登录用户有权管理的文档（管理员全部，非管理员仅本人上传的文档）.
     * <p>
     * 支持标题关键词、处理状态（含 PROCESSING 复合态）与可见范围筛选，
     * 条件叠加在授权谓词之上，分页与总数由 SQL 下推.
     */
    DocumentPage listDocuments(String keyword, String status, String visibility, int page, int size);

    void deleteDocument(Long id);

    DocumentStatus getDocumentStatus(Long id);
}

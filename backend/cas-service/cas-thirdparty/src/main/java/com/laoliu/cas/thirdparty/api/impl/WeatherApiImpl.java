package com.laoliu.cas.thirdparty.api.impl;

import com.laoliu.cas.common.exception.BusinessException;
import com.laoliu.cas.common.exception.code.CommonErrorCode;
import com.laoliu.cas.thirdparty.api.WeatherApi;
import com.laoliu.cas.thirdparty.interfaces.dto.response.WeatherResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.HashMap;
import java.util.Map;

/**
 * @author forever-king
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WeatherApiImpl implements WeatherApi {

    private final RestTemplate restTemplate;

    @Value("${weather.api.url}")
    private String weatherApiUrl;

    @Value("${weather.api.id}")
    private String apiId;

    @Value("${weather.api.key}")
    private String apiKey;

    @Override
    @Cacheable(value = "weather", key = "#sheng + ':' + #place")
    public WeatherResponse getWeather(String sheng, String place) {
        long startMs = System.currentTimeMillis();
        try {
            log.info("weather_query_start province={} city={}", sheng, place);

            // 用 UriComponentsBuilder 显式 URL 编码，避免中文参数在 URL 中被错误处理
            String url = UriComponentsBuilder.fromHttpUrl(weatherApiUrl)
                    .queryParam("id", apiId)
                    .queryParam("key", apiKey)
                    .queryParam("sheng", sheng)
                    .queryParam("place", place)
                    .build()
                    .encode()
                    .toUriString();

            // 日志中的 URL 必须剔除 key 查询参数：第三方 API 密钥不随日志扩散
            // （保留 id 与省市参数，便于排查中文参数编码问题）
            String logUrl = UriComponentsBuilder.fromHttpUrl(weatherApiUrl)
                    .queryParam("id", apiId)
                    .queryParam("sheng", sheng)
                    .queryParam("place", place)
                    .build()
                    .encode()
                    .toUriString();
            log.info("请求URL(已脱敏): {}", logUrl);

            WeatherResponse response = restTemplate.getForObject(url, WeatherResponse.class);

            if (response == null || response.getCode() != 200) {
                log.warn("weather_query_failed province={} city={} durationMs={} response={}",
                        sheng, place, System.currentTimeMillis() - startMs, response);
                throw new BusinessException(CommonErrorCode.WEATHER_QUERY_FAILED);
            }

            log.info("weather_query_completed province={} city={} durationMs={}",
                    sheng, place, System.currentTimeMillis() - startMs);
            return response;
        } catch (BusinessException e) {
            // 非 200 已在上方记录 weather_query_failed，避免再打一遍 error
            throw e;
        } catch (Exception e) {
            // 第三方超时/网络抖动由上层降级为默认展示对象，此处仅 WARN 记录原因避免 ERROR 刷屏
            log.warn("weather_query_error province={} city={} durationMs={} reason={}",
                    sheng, place, System.currentTimeMillis() - startMs, e.toString());
            throw new BusinessException(CommonErrorCode.WEATHER_QUERY_FAILED);
        }
    }
}

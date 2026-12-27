package com.laoliu.cas.thirdparty.interfaces.controller;

import com.laoliu.cas.common.exception.BusinessException;
import com.laoliu.cas.common.exception.code.CommonErrorCode;
import com.laoliu.cas.common.result.CommonResult;
import com.laoliu.cas.thirdparty.api.WeatherApi;
import com.laoliu.cas.thirdparty.interfaces.dto.response.WeatherResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * WeatherController 天气降级测试
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("天气接口降级测试")
class WeatherControllerTest {

    @Mock
    private WeatherApi weatherApi;

    @Mock
    private RestTemplate restTemplate;

    private WeatherController controller;

    @BeforeEach
    void setUp() {
        controller = new WeatherController(weatherApi, restTemplate);
    }

    @Test
    @DisplayName("第三方天气查询成功时原样返回")
    void shouldReturnWeatherWhenApiSuccess() {
        WeatherResponse ok = new WeatherResponse();
        ok.setCode(200);
        ok.setShi("杭州");
        ok.setWeather1("晴");
        ok.setTemp("25");
        when(weatherApi.getWeather("浙江", "杭州")).thenReturn(ok);

        CommonResult<WeatherResponse> result = controller.getWeatherInfo("浙江", "杭州");

        assertEquals(200, result.getCode());
        assertSame(ok, result.getData());
    }

    @Test
    @DisplayName("第三方天气查询失败时返回降级展示对象而非抛异常")
    void shouldDegradeWhenApiThrows() {
        when(weatherApi.getWeather("浙江", "杭州"))
                .thenThrow(new BusinessException(CommonErrorCode.WEATHER_QUERY_FAILED));

        CommonResult<WeatherResponse> result = controller.getWeatherInfo("浙江", "杭州");

        assertEquals(200, result.getCode());
        assertNotNull(result.getData());
        assertEquals(503, result.getData().getCode());
        assertEquals("杭州", result.getData().getShi());
        assertEquals("天气暂不可用", result.getData().getWeather1());
        assertEquals("", result.getData().getTemp());
    }

    @Test
    @DisplayName("IP 定位接口超时时返回降级展示对象")
    void shouldDegradeWhenIpLocationFails() {
        when(restTemplate.getForObject(eq("https://myip.ipip.net"), eq(String.class)))
                .thenThrow(new RuntimeException("Connection timed out"));

        CommonResult<WeatherResponse> result = controller.getLocalWeather();

        assertEquals(200, result.getCode());
        assertNotNull(result.getData());
        assertEquals("天气暂不可用", result.getData().getWeather1());
        verifyNoInteractions(weatherApi);
    }

    @Test
    @DisplayName("IP 定位结果无法解析时返回降级展示对象")
    void shouldDegradeWhenIpLocationUnparsable() {
        when(restTemplate.getForObject(eq("https://myip.ipip.net"), eq(String.class)))
                .thenReturn("当前 IP：127.0.0.1 来自于：本地");

        CommonResult<WeatherResponse> result = controller.getLocalWeather();

        assertEquals(200, result.getCode());
        assertEquals("天气暂不可用", result.getData().getWeather1());
        verifyNoInteractions(weatherApi);
    }

    @Test
    @DisplayName("IP 定位成功但天气查询失败时保留城市信息并降级")
    void shouldDegradeWhenLocalWeatherApiFails() {
        when(restTemplate.getForObject(eq("https://myip.ipip.net"), eq(String.class)))
                .thenReturn("当前 IP：120.199.7.36  来自于：中国 浙江 杭州  移动");
        when(weatherApi.getWeather("浙江", "杭州"))
                .thenThrow(new BusinessException(CommonErrorCode.WEATHER_QUERY_FAILED));

        CommonResult<WeatherResponse> result = controller.getLocalWeather();

        assertEquals(200, result.getCode());
        assertEquals("杭州", result.getData().getShi());
        assertEquals("天气暂不可用", result.getData().getWeather1());
    }

    @Test
    @DisplayName("省份或城市为空仍返回 400 参数错误")
    void shouldRejectBlankParams() {
        assertEquals(400, controller.getWeatherInfo("", "杭州").getCode());
        assertEquals(400, controller.getWeatherInfo("浙江", " ").getCode());
        verifyNoInteractions(weatherApi, restTemplate);
    }
}

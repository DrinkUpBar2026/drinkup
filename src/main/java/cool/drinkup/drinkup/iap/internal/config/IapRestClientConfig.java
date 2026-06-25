package cool.drinkup.drinkup.iap.internal.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * 调用 Apple 验票接口的 RestClient（独立配置超时，避免影响其它模块）
 */
@Configuration
public class IapRestClientConfig {

    @Bean(name = "appleRestClient")
    public RestClient appleRestClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(15000);
        return RestClient.builder().requestFactory(factory).build();
    }
}

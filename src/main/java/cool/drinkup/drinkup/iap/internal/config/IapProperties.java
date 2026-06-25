package cool.drinkup.drinkup.iap.internal.config;

import java.util.HashMap;
import java.util.Map;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 内购相关配置（prefix: drinkup.iap）
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "drinkup.iap")
public class IapProperties {

    /** Apple App 专用共享密钥（App Store Connect 生成），验票必需 */
    private String appleSharedSecret;

    /** 期望的 App Bundle ID，用于校验收据归属；为空则跳过该校验 */
    private String bundleId;

    /** 生产环境验票地址 */
    private String verifyUrlProd = "https://buy.itunes.apple.com/verifyReceipt";

    /** 沙盒环境验票地址 */
    private String verifyUrlSandbox = "https://sandbox.itunes.apple.com/verifyReceipt";

    /** 商品 ID -> 会员顺延天数。例：monthly=30, yearly=365 */
    private Map<String, Integer> productDays = new HashMap<>();

    /**
     * 取某商品对应的会员天数，未配置返回 null
     */
    public Integer daysOf(String productId) {
        return productId == null ? null : productDays.get(productId);
    }
}

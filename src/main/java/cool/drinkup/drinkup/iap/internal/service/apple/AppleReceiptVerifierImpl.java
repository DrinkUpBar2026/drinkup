package cool.drinkup.drinkup.iap.internal.service.apple;

import com.fasterxml.jackson.databind.JsonNode;
import cool.drinkup.drinkup.iap.internal.config.IapProperties;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * 通过 Apple 旧版 verifyReceipt 接口校验收据。
 * 接口虽为 legacy 但仍受支持，配合 react-native-iap 的 base64 收据足够稳妥；
 * 已抽象为接口，后续可平滑替换为 App Store Server API。
 */
@Slf4j
@Service
public class AppleReceiptVerifierImpl implements AppleReceiptVerifier {

    /** 沙盒收据被发往生产环境时苹果返回的状态码 */
    private static final int STATUS_SANDBOX_RECEIPT = 21007;

    private final RestClient appleRestClient;
    private final IapProperties properties;

    public AppleReceiptVerifierImpl(
            @Qualifier("appleRestClient") RestClient appleRestClient, IapProperties properties) {
        this.appleRestClient = appleRestClient;
        this.properties = properties;
    }

    @Override
    public AppleVerifyResult verify(String base64Receipt) {
        JsonNode prod = callApple(properties.getVerifyUrlProd(), base64Receipt);
        int status = prod.path("status").asInt(-1);
        // 21007：把沙盒收据发到了生产，按苹果惯例改打沙盒
        if (status == STATUS_SANDBOX_RECEIPT) {
            log.info("收据来自沙盒，改打沙盒验票地址");
            JsonNode sandbox = callApple(properties.getVerifyUrlSandbox(), base64Receipt);
            return parse(sandbox);
        }
        return parse(prod);
    }

    private JsonNode callApple(String url, String base64Receipt) {
        Map<String, Object> body = new HashMap<>();
        body.put("receipt-data", base64Receipt);
        // password(共享密钥)仅自动续费订阅才需要；消耗型可不传，传空值反而可能触发 21004
        String sharedSecret = properties.getAppleSharedSecret();
        if (sharedSecret != null && !sharedSecret.isBlank()) {
            body.put("password", sharedSecret);
        }
        body.put("exclude-old-transactions", false);
        try {
            JsonNode resp = appleRestClient
                    .post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            if (resp == null) {
                throw new AppleVerifyException("苹果验票返回空响应: " + url);
            }
            return resp;
        } catch (AppleVerifyException e) {
            throw e;
        } catch (Exception e) {
            throw new AppleVerifyException("调用苹果验票失败: " + url, e);
        }
    }

    private AppleVerifyResult parse(JsonNode root) {
        int status = root.path("status").asInt(-1);
        JsonNode receipt = root.path("receipt");
        String bundleId = receipt.path("bundle_id").asText(null);
        String environment = root.path("environment").asText(null);

        List<AppleVerifyResult.AppleTransaction> transactions = new ArrayList<>();
        JsonNode inApp = receipt.path("in_app");
        if (inApp.isArray()) {
            for (JsonNode node : inApp) {
                transactions.add(toTransaction(node));
            }
        }
        return new AppleVerifyResult(status, bundleId, environment, transactions);
    }

    private AppleVerifyResult.AppleTransaction toTransaction(JsonNode node) {
        String productId = node.path("product_id").asText(null);
        String transactionId = node.path("transaction_id").asText(null);
        ZonedDateTime purchaseDate = null;
        String ms = node.path("purchase_date_ms").asText(null);
        if (ms != null && !ms.isBlank()) {
            purchaseDate = Instant.ofEpochMilli(Long.parseLong(ms)).atZone(ZoneOffset.UTC);
        }
        return new AppleVerifyResult.AppleTransaction(productId, transactionId, purchaseDate);
    }
}

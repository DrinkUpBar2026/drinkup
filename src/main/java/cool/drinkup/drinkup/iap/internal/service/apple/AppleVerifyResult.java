package cool.drinkup.drinkup.iap.internal.service.apple;

import java.time.ZonedDateTime;
import java.util.List;

/**
 * 苹果验票解析结果
 *
 * @param status        苹果返回的 status（0 表示有效）
 * @param bundleId      收据所属的 App Bundle ID
 * @param environment   "Production" / "Sandbox"
 * @param transactions  收据内的购买条目（in_app）
 */
public record AppleVerifyResult(
        int status, String bundleId, String environment, List<AppleTransaction> transactions) {

    public boolean isValid() {
        return status == 0;
    }

    /**
     * 单条购买记录
     *
     * @param productId     商品 ID
     * @param transactionId 交易号（唯一）
     * @param purchaseDate  购买时间
     */
    public record AppleTransaction(String productId, String transactionId, ZonedDateTime purchaseDate) {}
}

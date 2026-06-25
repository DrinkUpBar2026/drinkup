package cool.drinkup.drinkup.iap.internal.service.apple;

/**
 * 苹果收据校验器（接口，便于后续替换为 App Store Server API）
 */
public interface AppleReceiptVerifier {

    /**
     * 校验 base64 收据。内部按苹果惯例「先打生产，遇 21007 再打沙盒」。
     *
     * @param base64Receipt 客户端上送的收据
     * @return 解析结果
     * @throws AppleVerifyException 网络异常或苹果返回不可解析时
     */
    AppleVerifyResult verify(String base64Receipt);
}

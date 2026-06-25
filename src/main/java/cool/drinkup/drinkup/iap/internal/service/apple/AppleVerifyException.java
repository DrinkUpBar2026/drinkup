package cool.drinkup.drinkup.iap.internal.service.apple;

/**
 * 苹果验票过程中的异常（网络失败、返回不可解析等）
 */
public class AppleVerifyException extends RuntimeException {

    public AppleVerifyException(String message) {
        super(message);
    }

    public AppleVerifyException(String message, Throwable cause) {
        super(message, cause);
    }
}

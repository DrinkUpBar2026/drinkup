package cool.drinkup.drinkup.iap.internal.service;

/**
 * 内购业务异常（验票无效、商品未配置、收据归属不符等），消息可直接回传前端。
 */
public class IapException extends RuntimeException {

    public IapException(String message) {
        super(message);
    }
}

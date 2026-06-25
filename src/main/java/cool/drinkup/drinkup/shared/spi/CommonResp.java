package cool.drinkup.drinkup.shared.spi;

import lombok.Data;

@Data
public class CommonResp<T> {

    /** 需要订阅会员（免费额度用尽 / 高级功能受限），前端据此弹付费弹窗 */
    public static final int CODE_NEED_SUBSCRIPTION = 402;

    private T data;
    private String message;
    private Integer code;

    public static <T> CommonResp<T> error(String message, Integer code) {
        CommonResp<T> resp = new CommonResp<>();
        resp.setMessage(message);
        resp.setCode(code);
        return resp;
    }

    public static <T> CommonResp<T> success(T data) {
        CommonResp<T> resp = new CommonResp<>();
        resp.setData(data);
        resp.setMessage("success");
        resp.setCode(0);
        return resp;
    }

    public static <T> CommonResp<T> error(String message) {
        CommonResp<T> resp = new CommonResp<>();
        resp.setMessage(message);
        resp.setCode(-1);
        return resp;
    }
}

package cool.drinkup.drinkup.iap.internal.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

/**
 * 内购订单实体
 * 记录每一笔 Apple 内购，并以 appleTransactionId 唯一约束防止重复入账。
 */
@Entity
@Table(
        name = "iap_order",
        indexes = {@Index(name = "uk_apple_transaction_id", columnList = "apple_transaction_id", unique = true)})
@Getter
@Setter
public class IapOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 下单用户 ID */
    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** Apple 商品 ID，如 cool.drinkup.membership.monthly / yearly */
    @Column(name = "product_id", nullable = false)
    private String productId;

    /** Apple 交易号，唯一，用于防止同一笔交易重复入账 */
    @Column(name = "apple_transaction_id", nullable = false, unique = true)
    private String appleTransactionId;

    /** 原始收据（base64），排查用 */
    @Column(name = "original_receipt", columnDefinition = "LONGTEXT")
    private String originalReceipt;

    /** Apple 返回的购买时间 */
    @Column(name = "purchase_date", columnDefinition = "DATETIME")
    private ZonedDateTime purchaseDate;

    /** 本单为会员顺延的天数（月≈30/31，年≈365） */
    @Column(name = "granted_days")
    private Integer grantedDays;

    /** 校验状态 */
    @Enumerated(EnumType.STRING)
    @Column(name = "verify_status", nullable = false)
    private IapVerifyStatus verifyStatus;

    @CreationTimestamp
    @Column(name = "create_date", updatable = false, columnDefinition = "DATETIME")
    private ZonedDateTime createDate = ZonedDateTime.now(ZoneOffset.UTC);
}

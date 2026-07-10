package cool.drinkup.drinkup.webpayment.internal.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/** 网页支付订单。providerPaymentId 唯一，保证支付回调重复投递时不重复发会员。 */
@Entity
@Table(
        name = "web_payment_order",
        indexes = {@Index(name = "uk_web_provider_payment_id", columnList = "provider_payment_id", unique = true)})
@Getter
@Setter
public class WebPaymentOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "provider", nullable = false)
    private String provider;

    @Column(name = "provider_payment_id", nullable = false, unique = true)
    private String providerPaymentId;

    @Column(name = "plan_code", nullable = false)
    private String planCode;

    @Column(name = "amount_total")
    private Long amountTotal;

    @Column(name = "currency", length = 8)
    private String currency;

    @Column(name = "granted_days", nullable = false)
    private Integer grantedDays;

    @CreationTimestamp
    @Column(name = "create_date", updatable = false, columnDefinition = "DATETIME")
    private ZonedDateTime createDate = ZonedDateTime.now(ZoneOffset.UTC);
}

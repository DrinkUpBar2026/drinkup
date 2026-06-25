package cool.drinkup.drinkup.iap.internal.service;

import cool.drinkup.drinkup.iap.internal.config.IapProperties;
import cool.drinkup.drinkup.iap.internal.model.IapOrder;
import cool.drinkup.drinkup.iap.internal.model.IapVerifyStatus;
import cool.drinkup.drinkup.iap.internal.repository.IapOrderRepository;
import cool.drinkup.drinkup.iap.internal.service.apple.AppleReceiptVerifier;
import cool.drinkup.drinkup.iap.internal.service.apple.AppleVerifyResult;
import cool.drinkup.drinkup.iap.internal.service.apple.AppleVerifyResult.AppleTransaction;
import cool.drinkup.drinkup.user.spi.MembershipDTO;
import cool.drinkup.drinkup.user.spi.MembershipFacade;
import java.util.Comparator;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 内购核心流程：验票 → 校验归属 → 选定交易 → 防重复入账 → 记单 → 开通会员。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IapService {

    private final AppleReceiptVerifier verifier;
    private final IapOrderRepository orderRepository;
    private final IapProperties properties;
    private final MembershipFacade membershipFacade;

    /**
     * 校验收据并为用户开通/顺延会员。
     *
     * @param userId        当前登录用户
     * @param base64Receipt 客户端上送的收据
     * @param transactionId 客户端上送的交易号（可空，用于精确定位本次购买）
     * @return 开通后的会员状态
     */
    @Transactional
    public MembershipDTO verifyAndGrant(Long userId, String base64Receipt, String transactionId) {
        if (!StringUtils.hasText(base64Receipt)) {
            throw new IapException("收据为空");
        }
        AppleVerifyResult result = verifier.verify(base64Receipt);
        if (!result.isValid()) {
            throw new IapException("收据校验未通过，status=" + result.status());
        }
        checkBundleId(result.bundleId());

        AppleTransaction tx = selectTransaction(result, transactionId);
        Integer days = properties.daysOf(tx.productId());
        if (days == null) {
            throw new IapException("未知商品: " + tx.productId());
        }

        // 防重复入账：同一笔交易已处理则幂等返回当前会员状态
        if (orderRepository.existsByAppleTransactionId(tx.transactionId())) {
            log.info("交易已处理，幂等返回: txId={} userId={}", tx.transactionId(), userId);
            return membershipFacade.getMembership(userId);
        }

        saveOrder(userId, tx, base64Receipt, days);
        MembershipDTO membership = membershipFacade.extendMembership(userId, days);
        log.info("开通会员成功: userId={} product={} +{}天", userId, tx.productId(), days);
        return membership;
    }

    private void checkBundleId(String bundleId) {
        String expected = properties.getBundleId();
        if (StringUtils.hasText(expected) && !expected.equals(bundleId)) {
            throw new IapException("收据归属不符: " + bundleId);
        }
    }

    /**
     * 选定本次要入账的交易：优先按客户端给的 transactionId 精确匹配；
     * 否则取收据中购买时间最新、且商品已配置的一条。
     */
    private AppleTransaction selectTransaction(AppleVerifyResult result, String transactionId) {
        if (result.transactions().isEmpty()) {
            throw new IapException("收据中无购买记录");
        }
        if (StringUtils.hasText(transactionId)) {
            return result.transactions().stream()
                    .filter(t -> transactionId.equals(t.transactionId()))
                    .findFirst()
                    .orElseThrow(() -> new IapException("收据中找不到交易: " + transactionId));
        }
        return result.transactions().stream()
                .filter(t -> properties.daysOf(t.productId()) != null)
                .max(Comparator.comparing(
                        AppleTransaction::purchaseDate, Comparator.nullsFirst(Comparator.naturalOrder())))
                .orElseThrow(() -> new IapException("收据中无可识别的会员商品"));
    }

    private void saveOrder(Long userId, AppleTransaction tx, String base64Receipt, int days) {
        IapOrder order = new IapOrder();
        order.setUserId(userId);
        order.setProductId(tx.productId());
        order.setAppleTransactionId(Objects.requireNonNull(tx.transactionId(), "交易号为空"));
        order.setOriginalReceipt(base64Receipt);
        order.setPurchaseDate(tx.purchaseDate());
        order.setGrantedDays(days);
        order.setVerifyStatus(IapVerifyStatus.VERIFIED);
        orderRepository.save(order);
    }
}

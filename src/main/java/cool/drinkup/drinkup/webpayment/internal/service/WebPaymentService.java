package cool.drinkup.drinkup.webpayment.internal.service;

import cool.drinkup.drinkup.user.spi.MembershipDTO;
import cool.drinkup.drinkup.user.spi.MembershipFacade;
import cool.drinkup.drinkup.webpayment.internal.controller.req.GrantWebPaymentRequest;
import cool.drinkup.drinkup.webpayment.internal.model.WebPaymentOrder;
import cool.drinkup.drinkup.webpayment.internal.repository.WebPaymentOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class WebPaymentService {
    private final WebPaymentOrderRepository orderRepository;
    private final MembershipFacade membershipFacade;

    @Transactional
    public MembershipDTO grant(GrantWebPaymentRequest request) {
        if (orderRepository.existsByProviderPaymentId(request.getProviderPaymentId())) {
            return membershipFacade.getMembership(request.getUserId());
        }
        int days = switch (request.getPlan()) {
            case "monthly" -> 30;
            case "yearly" -> 365;
            default -> throw new IllegalArgumentException("未知网页会员套餐: " + request.getPlan());
        };
        WebPaymentOrder order = new WebPaymentOrder();
        order.setUserId(request.getUserId());
        order.setProvider(request.getProvider());
        order.setProviderPaymentId(request.getProviderPaymentId());
        order.setPlanCode(request.getPlan());
        order.setAmountTotal(request.getAmountTotal());
        order.setCurrency(request.getCurrency());
        order.setGrantedDays(days);
        orderRepository.save(order);
        MembershipDTO membership = membershipFacade.extendMembership(request.getUserId(), days);
        log.info("网页支付开通会员: provider={} paymentId={} userId={} +{}天", request.getProvider(),
                request.getProviderPaymentId(), request.getUserId(), days);
        return membership;
    }
}

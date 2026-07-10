package cool.drinkup.drinkup.webpayment.internal.repository;

import cool.drinkup.drinkup.webpayment.internal.model.WebPaymentOrder;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WebPaymentOrderRepository extends JpaRepository<WebPaymentOrder, Long> {
    boolean existsByProviderPaymentId(String providerPaymentId);
}

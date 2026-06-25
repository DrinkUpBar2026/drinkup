package cool.drinkup.drinkup.iap.internal.repository;

import cool.drinkup.drinkup.iap.internal.model.IapOrder;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface IapOrderRepository extends JpaRepository<IapOrder, Long> {

    /** 按 Apple 交易号查订单，用于防止重复入账 */
    Optional<IapOrder> findByAppleTransactionId(String appleTransactionId);

    boolean existsByAppleTransactionId(String appleTransactionId);
}

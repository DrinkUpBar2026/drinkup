package cool.drinkup.drinkup.workflow.internal.repository;

import cool.drinkup.drinkup.workflow.internal.model.MaterialAiCache;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MaterialAiCacheRepository extends JpaRepository<MaterialAiCache, Long> {

    /**
     * 根据标准化后的原料 key 查缓存
     */
    Optional<MaterialAiCache> findByMaterialKey(String materialKey);
}

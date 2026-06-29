package cool.drinkup.drinkup.workflow.internal.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * 原料解读公用缓存：同一个原料名（标准化后）的 AI 解读所有用户共享一份。
 */
@Entity
@Table(name = "material_ai_cache")
@Getter
@Setter
public class MaterialAiCache {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 原料名标准化后的缓存命中 key（trim + 转小写）。 */
    @Column(name = "material_key", nullable = false, length = 190, unique = true)
    private String materialKey;

    @Column(name = "material_name", nullable = false, length = 255)
    private String materialName;

    /** markdown 解读全文。 */
    @Column(columnDefinition = "TEXT")
    private String interpretation;

    @Column(name = "created_date", columnDefinition = "TIMESTAMP DEFAULT CURRENT_TIMESTAMP")
    private ZonedDateTime createdDate = ZonedDateTime.now(ZoneOffset.UTC);

    @Column(name = "updated_date", columnDefinition = "TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP")
    private ZonedDateTime updatedDate = ZonedDateTime.now(ZoneOffset.UTC);
}

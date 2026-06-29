package cool.drinkup.drinkup.wine.internal.spi.impl;

import cool.drinkup.drinkup.favorite.spi.MadeObjectLoader;
import cool.drinkup.drinkup.favorite.spi.ObjectType;
import cool.drinkup.drinkup.shared.dto.Wine;
import cool.drinkup.drinkup.wine.internal.mapper.WineMapper;
import cool.drinkup.drinkup.wine.internal.repository.WineRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 酒单已调制对象加载器实现
 * 返回经 WineMapper 转换的 DTO（camelCase + 图片完整 URL），与收藏列表一致，供前端直接渲染。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WineMadeObjectLoader implements MadeObjectLoader<Wine> {

    private final WineRepository wineRepository;
    private final WineMapper wineMapper;

    @Override
    public Map<Long, Wine> loadObjects(List<Long> objectIds) {
        if (objectIds == null || objectIds.isEmpty()) {
            return Map.of();
        }
        return wineRepository.findAllById(objectIds).stream()
                .map(wineMapper::toWineVo)
                .collect(Collectors.toMap(wine -> Long.parseLong(wine.getId()), wine -> wine));
    }

    @Override
    public boolean validateObject(Long objectId) {
        if (objectId == null) {
            return false;
        }
        return wineRepository.existsById(objectId);
    }

    @Override
    public void afterMade(Long objectId, boolean isMade) {
        if (objectId == null) {
            log.warn("Wine ID is null, skipping afterMade callback");
            return;
        }

        log.info("Wine {} made status changed to: {}", objectId, isMade);
        // 可以在这里添加其他业务逻辑，比如更新统计信息等
    }

    @Override
    public ObjectType getMadeType() {
        return ObjectType.WINE;
    }
}

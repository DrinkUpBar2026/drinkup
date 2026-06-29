package cool.drinkup.drinkup.wine.internal.spi.impl;

import cool.drinkup.drinkup.favorite.spi.MadeObjectLoader;
import cool.drinkup.drinkup.favorite.spi.ObjectType;
import cool.drinkup.drinkup.shared.dto.UserWine;
import cool.drinkup.drinkup.wine.internal.mapper.UserWineMapper;
import cool.drinkup.drinkup.wine.internal.repository.UserWineRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 用户酒单已调制对象加载器实现
 * 返回经 UserWineMapper 转换的 DTO（camelCase + 图片完整 URL），与收藏列表一致，供前端直接渲染。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserWineMadeObjectLoader implements MadeObjectLoader<UserWine> {

    private final UserWineRepository userWineRepository;
    private final UserWineMapper userWineMapper;

    @Override
    public Map<Long, UserWine> loadObjects(List<Long> objectIds) {
        if (objectIds == null || objectIds.isEmpty()) {
            return Map.of();
        }
        return userWineRepository.findAllById(objectIds).stream()
                .map(userWineMapper::toWorkflowUserWineVo)
                .collect(Collectors.toMap(userWine -> Long.parseLong(userWine.getId()), userWine -> userWine));
    }

    @Override
    public boolean validateObject(Long objectId) {
        if (objectId == null) {
            return false;
        }
        return userWineRepository.existsById(objectId);
    }

    @Override
    public void afterMade(Long objectId, boolean isMade) {
        if (objectId == null) {
            log.warn("UserWine ID is null, skipping afterMade callback");
            return;
        }

        log.info("UserWine {} made status changed to: {}", objectId, isMade);
        // 可以在这里添加其他业务逻辑，比如更新统计信息、通知用户等
    }

    @Override
    public ObjectType getMadeType() {
        return ObjectType.USER_WINE;
    }
}

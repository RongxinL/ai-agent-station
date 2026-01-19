package cn.bugstack.ai.domain.agent.service.armory.business.data;

import cn.bugstack.ai.domain.agent.model.entity.ArmoryCommandEntity;
import cn.bugstack.ai.domain.agent.service.armory.factory.DefaultArmoryStrategyFactory;

/**
 * 数据加载策略接口
 */
public interface ILoadDataStrategy {
    /**
     * 加载数据
     * @param requestParameter -armory命令实体
     * @param dynamicContext -动态上下文
     */
    void loadData(ArmoryCommandEntity requestParameter, DefaultArmoryStrategyFactory.DynamicContext dynamicContext);
}

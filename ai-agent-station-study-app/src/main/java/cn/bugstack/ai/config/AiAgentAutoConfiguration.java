package cn.bugstack.ai.config;

import cn.bugstack.ai.domain.agent.model.entity.ArmoryCommandEntity;
import cn.bugstack.ai.domain.agent.model.valobj.enums.AiAgentEnumVO;
import cn.bugstack.ai.domain.agent.service.armory.factory.DefaultArmoryStrategyFactory;
import cn.bugstack.ai.types.common.Constants;
import cn.bugstack.wrench.design.framework.tree.StrategyHandler;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Configuration
@EnableConfigurationProperties(AiAgentAutoConfigProperties.class)
@ConditionalOnProperty(prefix = "spring.ai.agent.auto-config", name = "enabled", havingValue = "true")
public class AiAgentAutoConfiguration implements ApplicationListener<ApplicationReadyEvent> {

    @Resource
    private AiAgentAutoConfigProperties aiAgentAutoConfigProperties;
    @Resource
    private DefaultArmoryStrategyFactory defaultArmoryStrategyFactory;

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        try {
            log.info("ApplicationReadyEvent 事件触发，Ai Agent自动装配开始, 配置:{}", aiAgentAutoConfigProperties);
            // 1. 检查配置是否有效
            if(! aiAgentAutoConfigProperties.isEnabled()){
                log.info("Ai Agent自动装配未启用，跳过装配");
                return;
            }
            // 2. 获取需要自动装配的客户端id
            List<String> clientIds = aiAgentAutoConfigProperties.getClientIds();
            if(clientIds == null || clientIds.isEmpty()){
                log.info("Ai Agent自动装配客户端ID列表为空，跳过装配");
                return;
            }
            // 3. 解析客户端ID列表 以逗号分割的字符串 e.g. client-ids: 3101,3102,3103,3104
            List<String> commandIdList = new ArrayList<>();
            if (clientIds.size()==1 && clientIds.get(0).contains(Constants.SPLIT)){
                commandIdList = Arrays.stream(clientIds.get(0).split(Constants.SPLIT))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .collect(Collectors.toList());
            }else{
                commandIdList = clientIds;
            }
            log.info("开始 ChatClient 自动装配开始, 客户端ID列表:{}", commandIdList);

            // 4. 执行自动装配
            StrategyHandler<ArmoryCommandEntity, DefaultArmoryStrategyFactory.DynamicContext, String> armoryStrategyHandler =
                    defaultArmoryStrategyFactory.armoryStrategyHandler();

            String apply = armoryStrategyHandler.apply(
                    ArmoryCommandEntity.builder()
                            .commandType(AiAgentEnumVO.AI_CLIENT.getCode())
                            .commandIdList(commandIdList)
                            .build(),
                    new DefaultArmoryStrategyFactory.DynamicContext());
            log.info("Ai Agent 自动装配完成, 结果:{}", apply);

        } catch (Exception e) {
            log.info("Ai Agent 自动装配失败", e);
        }


    }
}

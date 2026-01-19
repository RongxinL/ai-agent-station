package cn.bugstack.ai.domain.agent.service.armory;

import cn.bugstack.ai.domain.agent.model.entity.ArmoryCommandEntity;
import cn.bugstack.ai.domain.agent.model.valobj.AiAgentEnumVO;
import cn.bugstack.ai.domain.agent.model.valobj.AiClientAdvisorVO;
import cn.bugstack.ai.domain.agent.model.valobj.AiClientModelVO;
import cn.bugstack.ai.domain.agent.model.valobj.AiClientVO;
import cn.bugstack.ai.domain.agent.service.armory.factory.DefaultArmoryStrategyFactory;
import cn.bugstack.wrench.design.framework.tree.StrategyHandler;
import com.alibaba.fastjson.JSON;
import io.modelcontextprotocol.client.McpAsyncClient;
import io.modelcontextprotocol.client.McpSyncClient;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.catalina.core.ApplicationContext;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * ChatModel 构建节点
 */
@Slf4j
@Service
public class AiClientModelNode extends AbstractArmorySupport{

    @Resource
    private AiClientAdvisorNode aiClientAdvisorNode;

    @Override
    protected String doApply(ArmoryCommandEntity requestParameter, DefaultArmoryStrategyFactory.DynamicContext dynamicContext) throws Exception {
        log.info("Ai Agent 构建，ChatModel 构建节点 {}", JSON.toJSONString(requestParameter));
        List<AiClientModelVO> aiClientModelVOList =  dynamicContext.getValue(AiAgentEnumVO.AI_CLIENT_MODEL.getDataName());
        if(aiClientModelVOList == null || aiClientModelVOList.isEmpty()){
            log.warn("没有需要被初始化的 ChatModel ");
            return null;
        }
        for(AiClientModelVO aiClientModelVO : aiClientModelVOList){
            String modelName = aiClientModelVO.getModelName();

            // 1. 获取对话模型关联的api
            String apiId = aiClientModelVO.getApiId();
            OpenAiApi openAiApi = getBean(AiAgentEnumVO.AI_CLIENT_API.getBeanName(apiId));

            // 2. 获取对话模型关联的 mcp工具
            List<String> toolMcpIds = aiClientModelVO.getToolMcpIds();
            List<McpSyncClient> mcpSyncClients = new ArrayList<>();
            for(String toolMcpId : toolMcpIds){
                mcpSyncClients.add(getBean(AiAgentEnumVO.AI_CLIENT_TOOL_MCP.getBeanName(toolMcpId)));
            }

            // 3. 创建 对话模型 注册Bean
            OpenAiChatModel openAiChatModel = OpenAiChatModel.builder()
                    .openAiApi(openAiApi)
                    .defaultOptions(OpenAiChatOptions.builder()
                            .model(modelName)
                            .toolCallbacks(new SyncMcpToolCallbackProvider(mcpSyncClients).getToolCallbacks())
                            .build())
                    .build();
            registBean(AiAgentEnumVO.AI_CLIENT_MODEL.getBeanName(aiClientModelVO.getModelId()),
                    OpenAiChatModel.class, openAiChatModel);
        }

        return router(requestParameter, dynamicContext);
    }

    @Override
    public StrategyHandler<ArmoryCommandEntity, DefaultArmoryStrategyFactory.DynamicContext, String> get(ArmoryCommandEntity armoryCommandEntity, DefaultArmoryStrategyFactory.DynamicContext dynamicContext) throws Exception {
        return aiClientAdvisorNode;
    }
}

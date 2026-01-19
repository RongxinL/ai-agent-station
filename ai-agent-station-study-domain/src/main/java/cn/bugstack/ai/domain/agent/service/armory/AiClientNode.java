package cn.bugstack.ai.domain.agent.service.armory;

import cn.bugstack.ai.domain.agent.model.entity.ArmoryCommandEntity;
import cn.bugstack.ai.domain.agent.model.valobj.AiAgentEnumVO;
import cn.bugstack.ai.domain.agent.model.valobj.AiClientAdvisorVO;
import cn.bugstack.ai.domain.agent.model.valobj.AiClientSystemPromptVO;
import cn.bugstack.ai.domain.agent.model.valobj.AiClientVO;
import cn.bugstack.ai.domain.agent.service.armory.factory.DefaultArmoryStrategyFactory;
import cn.bugstack.wrench.design.framework.tree.StrategyHandler;
import com.alibaba.fastjson.JSON;
import io.modelcontextprotocol.client.McpSyncClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.PromptChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * AiClient客户端 构建节点
 */
@Slf4j
@Service
public class AiClientNode extends AbstractArmorySupport {
    @Override
    protected String doApply(ArmoryCommandEntity armoryCommandEntity, DefaultArmoryStrategyFactory.DynamicContext dynamicContext) throws Exception {
        log.info("Ai Agent 构建，AiClient 构建节点 {}", JSON.toJSONString(armoryCommandEntity));
        List<AiClientVO> aiClientVOList =  dynamicContext.getValue(AiAgentEnumVO.AI_CLIENT.getDataName());
        if(aiClientVOList == null || aiClientVOList.isEmpty()){
            log.warn("没有需要被初始化的 AiClient 客户端 ");
            return router(armoryCommandEntity, dynamicContext);
        }

        Map<String, AiClientSystemPromptVO> systemPromptMap = dynamicContext.getValue(AiAgentEnumVO.AI_CLIENT_SYSTEM_PROMPT.getDataName());

        for(AiClientVO aiClientVO : aiClientVOList){
            // 1. 获取 client 关联的对话模型
            String modelBeanName = AiAgentEnumVO.AI_CLIENT_MODEL.getBeanName(aiClientVO.getModelId());
            OpenAiChatModel openAiChatModel = getBean(modelBeanName);

            // 2. 获取 client 关联的系统提示词 todo
            StringBuilder defaultSystem = new StringBuilder("Ai 智能体 \r\n");
            List<String> promptIdList = aiClientVO.getPromptIdList();
            for (String promptId : promptIdList) {
                AiClientSystemPromptVO aiClientSystemPromptVO = systemPromptMap.get(promptId);
                defaultSystem.append(aiClientSystemPromptVO.getPromptContent());
            }


            // 3. 获取 client 关联的mcp工具
            List<String> mcpIdList = aiClientVO.getMcpIdList();
            List<McpSyncClient> mcpSyncClientList = new ArrayList<>();
            for(String mcpId : mcpIdList){
                String beanName = AiAgentEnumVO.AI_CLIENT_TOOL_MCP.getBeanName(mcpId);
                McpSyncClient mcpSyncClient = getBean(beanName);
                mcpSyncClientList.add(mcpSyncClient);
            }
            ToolCallback[] toolCallbacks = new SyncMcpToolCallbackProvider(mcpSyncClientList).getToolCallbacks();

            // 4. 获取 client 关联的mcp顾问角色
            List<String> advisorIdList = aiClientVO.getAdvisorIdList();
            List<Advisor> advisorList = new ArrayList<>();
            for(String advisorId : advisorIdList){
                String beanName = AiAgentEnumVO.AI_CLIENT_ADVISOR.getBeanName(advisorId);
                Advisor advisor = getBean(beanName);
                advisorList.add(advisor);
            }

            // 6. 构建 ChatClient 并 注册为bean
            ChatClient chatClient = ChatClient.builder(openAiChatModel)
                    .defaultSystem(defaultSystem.toString())
                    .defaultToolCallbacks(toolCallbacks)
                    .defaultAdvisors(advisorList)
                    .build();
            registBean(AiAgentEnumVO.AI_CLIENT.getBeanName(aiClientVO.getClientId()),
                    ChatClient.class, chatClient);
        }
        return router(armoryCommandEntity, dynamicContext);
    }

    @Override
    public StrategyHandler<ArmoryCommandEntity, DefaultArmoryStrategyFactory.DynamicContext, String> get(ArmoryCommandEntity armoryCommandEntity, DefaultArmoryStrategyFactory.DynamicContext dynamicContext) throws Exception {
        return defaultStrategyHandler;
    }
}

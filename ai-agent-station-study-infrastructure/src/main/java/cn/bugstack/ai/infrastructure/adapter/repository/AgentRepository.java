package cn.bugstack.ai.infrastructure.adapter.repository;

import cn.bugstack.ai.domain.agent.adapter.repository.IAgentRepository;
import cn.bugstack.ai.domain.agent.model.valobj.*;

import java.util.*;

import cn.bugstack.ai.domain.agent.model.valobj.enums.AiAgentClientTypeEnumVO;
import cn.bugstack.ai.infrastructure.dao.*;
import cn.bugstack.ai.infrastructure.dao.po.*;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import static cn.bugstack.ai.domain.agent.model.valobj.enums.AiAgentEnumVO.*;

@Slf4j
@Repository
public class AgentRepository implements IAgentRepository {

    @Resource
    private IAiClientConfigDao aiClientConfigDao;
    @Resource
    private IAiClientApiDao aiClientApiDao;
    @Resource
    private IAiClientModelDao aiClientModelDao;
    @Resource
    private IAiClientToolMcpDao aiClientToolMcpDao;
    @Resource
    private IAiClientSystemPromptDao aiClientSystemPromptDao;
    @Resource
    private IAiClientAdvisorDao aiClientAdvisorDao;
    @Resource
    private IAiClientDao aiClientDao;
    @Autowired
    private IAiAgentFlowConfigDao iAiAgentFlowConfigDao;

    @Override
    public List<AiClientApiVO> queryAiClientApiVOListByClientIds(List<String> clientIdList) {
        if (clientIdList == null || clientIdList.isEmpty()) {
            return List.of();
        }
        List<AiClientApiVO> result = new ArrayList<>();
        for( String clientId: clientIdList){
            // 1. 通过clientId查询关联的modelId
            List<AiClientConfig> configs = aiClientConfigDao.queryBySourceTypeAndId(AI_CLIENT.getCode(), clientId);
            for (AiClientConfig config: configs) {
                // 2. 通过modelId查询关联的api
                AiClientModel aiClientModel = aiClientModelDao.queryByModelId(config.getTargetId());
                if (aiClientModel != null && aiClientModel.getStatus() == 1) {
                    String apiId = aiClientModel.getApiId();
                    // 3. 通过apiId查询关联的api配置
                    AiClientApi aiClientApi = aiClientApiDao.queryByApiId(apiId);

                    if (aiClientApi != null && aiClientApi.getStatus() == 1) {
                        // 4. 封装返回的VO对象
                        AiClientApiVO apiVO = AiClientApiVO.builder()
                                .apiId(aiClientApi.getApiId())
                                .baseUrl(aiClientApi.getBaseUrl())
                                .apiKey(aiClientApi.getApiKey())
                                .completionsPath(aiClientApi.getCompletionsPath())
                                .embeddingsPath(aiClientApi.getEmbeddingsPath())
                                .build();
                        // 避免重复添加相同的API配置
                        if (result.stream().noneMatch(vo -> vo.getApiId().equals(apiVO.getApiId()))) {
                            result.add(apiVO);
                        }
                    }

                }
            }
        }
        return result;
    }

    /* 根据 客户端ID列表 查询 AI客户端模型 VO列表 */
    @Override
    public List<AiClientModelVO> queryAiClientModelVOListByClientIds(List<String> clientIdList) {
        if (clientIdList == null || clientIdList.isEmpty()) {
            return List.of();
        }
        List<AiClientModelVO> result = new ArrayList<>();
        for( String clientId: clientIdList){
            // 1. 通过clientId查询关联的modelId
            List<AiClientConfig> configs = aiClientConfigDao.queryBySourceTypeAndId(AI_CLIENT.getCode(), clientId);
            for (AiClientConfig config: configs) {
                // 2. 通过modelId查询关联的api
                AiClientModel aiClientModel = aiClientModelDao.queryByModelId(config.getTargetId());
                if (aiClientModel != null && aiClientModel.getStatus() == 1) {
                    // 3. 查询关联的tool_mcp配置
                    String modelId = aiClientModel.getModelId();
                    // 3.1 查询此模型的配置
                    List<AiClientConfig> aiClientConfigs = aiClientConfigDao.queryBySourceTypeAndId(AI_CLIENT_MODEL.getCode(), modelId);
                    List<String> toolMcpIds = new ArrayList<>();
                    for(AiClientConfig aiClientConfig: aiClientConfigs){
                        if(AI_CLIENT_TOOL_MCP.getCode().equals(aiClientConfig.getTargetType()) && aiClientConfig.getStatus() == 1){
                            toolMcpIds.add(aiClientConfig.getTargetId());
                        }
                    }

                    // 4. 封装返回的VO对象
                    AiClientModelVO aiClientModelVO = AiClientModelVO.builder()
                            .modelId(modelId)
                            .apiId(aiClientModel.getApiId())
                            .toolMcpIds(toolMcpIds)
                            .modelName(aiClientModel.getModelName())
                            .modelType(aiClientModel.getModelType())
                            .build();

                    if (result.stream().noneMatch(vo -> vo.getApiId().equals(aiClientModelVO.getModelId()))) {
                        result.add(aiClientModelVO);
                    }
                }
            }
        }
        return result;
    }

    /* 根据 客户端ID列表 查询 AI客户端Mcp工具 VO列表 */
    @Override
    public List<AiClientToolMcpVO> queryAiClientToolMcpVOListByClientIds(List<String> clientIdList) {
        if (clientIdList == null || clientIdList.isEmpty()) {
            return List.of();
        }

        List<AiClientToolMcpVO> result = new ArrayList<>();
        Set<String> processedMcpIds = new HashSet<>();

        for (String clientId : clientIdList) {
            // 1. 通过clientId查询关联的model配置
            List<AiClientConfig> clientConfigs = aiClientConfigDao.queryBySourceTypeAndId(AI_CLIENT.getCode(), clientId);

            for (AiClientConfig clientConfig : clientConfigs) {
                if (AI_CLIENT_MODEL.getCode().equals(clientConfig.getTargetType()) && clientConfig.getStatus() == 1) {
                    String modelId = clientConfig.getTargetId();

                    // 2. 通过modelId查询关联的tool_mcp配置
                    List<AiClientConfig> modelConfigs = aiClientConfigDao.queryBySourceTypeAndId(AI_CLIENT_MODEL.getCode(), modelId);

                    for (AiClientConfig modelConfig : modelConfigs) {
                        if (AI_CLIENT_TOOL_MCP.getCode().equals(modelConfig.getTargetType()) && modelConfig.getStatus() == 1) {
                            String mcpId = modelConfig.getTargetId();

                            // 避免重复处理相同的mcpId
                            if (processedMcpIds.contains(mcpId)) {
                                continue;
                            }
                            processedMcpIds.add(mcpId);

                            // 3. 通过mcpId查询ai_client_tool_mcp表获取MCP工具配置
                            AiClientToolMcp toolMcp = aiClientToolMcpDao.queryByMcpId(mcpId);
                            if (toolMcp != null && toolMcp.getStatus() == 1) {
                                // 4. 转换为VO对象
                                AiClientToolMcpVO mcpVO = AiClientToolMcpVO.builder()
                                        .mcpId(toolMcp.getMcpId())
                                        .mcpName(toolMcp.getMcpName())
                                        .transportType(toolMcp.getTransportType())
                                        .transportConfig(toolMcp.getTransportConfig())
                                        .requestTimeout(toolMcp.getRequestTimeout())
                                        .build();

                                String transportConfig = toolMcp.getTransportConfig();
                                String transportType = toolMcp.getTransportType();

                                try {
                                    if ("sse".equals(transportType)) {
                                        // 解析SSE配置
                                        ObjectMapper objectMapper = new ObjectMapper();
                                        AiClientToolMcpVO.TransportConfigSse transportConfigSse = objectMapper.readValue(transportConfig, AiClientToolMcpVO.TransportConfigSse.class);
                                        mcpVO.setTransportConfigSse(transportConfigSse);
                                    } else if ("stdio".equals(transportType)) {
                                        // 解析STDIO配置
                                        Map<String, AiClientToolMcpVO.TransportConfigStdio.Stdio> stdio = JSON.parseObject(transportConfig,
                                                new TypeReference<>() {
                                                });

                                        AiClientToolMcpVO.TransportConfigStdio transportConfigStdio = new AiClientToolMcpVO.TransportConfigStdio();
                                        transportConfigStdio.setStdio(stdio);

                                        mcpVO.setTransportConfigStdio(transportConfigStdio);
                                    }
                                } catch (Exception e) {
                                    log.error("解析传输配置失败: {}", e.getMessage(), e);
                                }
                                result.add(mcpVO);
                            }
                        }
                    }
                }
            }
        }

        return result;
    }

    /* 根据 客户端ID列表 查询 AI客户端系统提示词 VO列表 */
    @Override
    public Map<String, AiClientSystemPromptVO> queryAiClientSystemPromptVOListByClientIds(List<String> clientIdList) {
        if (clientIdList == null || clientIdList.isEmpty()) {
            return new HashMap<>();
        }
        Map<String, AiClientSystemPromptVO> resultMap = new HashMap<>();
        Set<String> processedPromptIds = new HashSet<>();

        for (String clientId : clientIdList) {
            // 1. 通过clientId查询关联的prompt配置
            List<AiClientConfig> configs = aiClientConfigDao.queryBySourceTypeAndId(AI_CLIENT.getCode(), clientId);
            for (AiClientConfig config: configs) {
                if("prompt".equals(config.getTargetType())){
                    String promptId = config.getTargetId();
                    // 避免重复处理相同的promptId
                    if (processedPromptIds.contains(promptId)) {
                        continue;
                    }
                    processedPromptIds.add(promptId);
                    // 3. 通过 promptId 查询 系统提示词
                    AiClientSystemPrompt aiClientSystemPrompt = aiClientSystemPromptDao.queryByPromptId(promptId);
                    if (aiClientSystemPrompt != null && aiClientSystemPrompt.getStatus() == 1) {
                        // 4. 封装返回的VO对象
                        AiClientSystemPromptVO aiClientSystemPromptVO = AiClientSystemPromptVO.builder()
                                .promptId(aiClientSystemPrompt.getPromptId())
                                .promptName(aiClientSystemPrompt.getPromptName())
                                .promptContent(aiClientSystemPrompt.getPromptContent())
                                .description(aiClientSystemPrompt.getDescription())
                                .status(aiClientSystemPrompt.getStatus())
                                .build();
                        resultMap.put(promptId, aiClientSystemPromptVO);
                        }
                }

            }
        }
        return resultMap;
    }

    /* 根据 客户端ID列表 查询 AI客户端顾问 VO列表 */
    @Override
    public List<AiClientAdvisorVO> queryAiClientAdvisorVOListByClientIds(List<String> clientIdList) {
        if (clientIdList == null || clientIdList.isEmpty()) {
            return List.of();
        }
        List<AiClientAdvisorVO> result = new ArrayList<>();
        Set<String> processedAdvisorIds = new HashSet<>();

        for (String clientId : clientIdList) {
            // 1. 查询客户端相关的advisor配置
            List<AiClientConfig> configs = aiClientConfigDao.queryBySourceTypeAndId("client", clientId);

            for (AiClientConfig config : configs) {
                if (config.getStatus() != 1 || !"advisor".equals(config.getTargetType())) {
                    continue;
                }

                String advisorId = config.getTargetId();
                if (processedAdvisorIds.contains(advisorId)) {
                    continue;
                }
                processedAdvisorIds.add(advisorId);

                // 2. 查询advisor详细信息
                AiClientAdvisor aiClientAdvisor = aiClientAdvisorDao.queryByAdvisorId(advisorId);
                if (aiClientAdvisor == null || aiClientAdvisor.getStatus() != 1) {
                    continue;
                }

                // todo 存疑
                // 3. 解析extParam中的配置 扩展参数配置 json
                AiClientAdvisorVO.ChatMemory chatMemory = null;
                AiClientAdvisorVO.RagAnswer ragAnswer = null;

                String extParam = aiClientAdvisor.getExtParam();
                if (extParam != null && !extParam.trim().isEmpty()) {
                    try {
                        if ("ChatMemory".equals(aiClientAdvisor.getAdvisorType())) {
                            // 解析chatMemory配置
                            chatMemory = JSON.parseObject(extParam, AiClientAdvisorVO.ChatMemory.class);
                        } else if ("RagAnswer".equals(aiClientAdvisor.getAdvisorType())) {
                            // 解析ragAnswer配置
                            ragAnswer = JSON.parseObject(extParam, AiClientAdvisorVO.RagAnswer.class);
                        }
                    } catch (Exception e) {
                        // 解析失败时忽略，使用默认值null
                    }
                }

                // 4. 构建AiClientAdvisorVO对象
                AiClientAdvisorVO advisorVO = AiClientAdvisorVO.builder()
                        .advisorId(aiClientAdvisor.getAdvisorId())
                        .advisorName(aiClientAdvisor.getAdvisorName())
                        .advisorType(aiClientAdvisor.getAdvisorType())
                        .orderNum(aiClientAdvisor.getOrderNum())
                        .chatMemory(chatMemory)
                        .ragAnswer(ragAnswer)
                        .build();

                result.add(advisorVO);
            }
        }

        return result;
    }

    /* 根据 客户端ID列表 查询 AI客户端 VO列表 */
    @Override
    public List<AiClientVO> queryAiClientVOListByClientIds(List<String> clientIdList) {
        if (clientIdList == null || clientIdList.isEmpty()) {
            return List.of();
        }

        List<AiClientVO> result = new ArrayList<>();
        Set<String> processedClientIds = new HashSet<>();

        for (String clientId : clientIdList) {
            if (processedClientIds.contains(clientId)) {
                continue;
            }
            processedClientIds.add(clientId);

            // 1. 查询客户端基本信息
            AiClient aiClient = aiClientDao.queryByClientId(clientId);
            if (aiClient == null || aiClient.getStatus() != 1) {
                continue;
            }

            // 2. 查询客户端相关配置
            List<AiClientConfig> configs = aiClientConfigDao.queryBySourceTypeAndId("client", clientId);

            String modelId = null;
            List<String> promptIdList = new ArrayList<>();
            List<String> mcpIdList = new ArrayList<>();
            List<String> advisorIdList = new ArrayList<>();

            for (AiClientConfig config : configs) {
                if (config.getStatus() != 1) {
                    continue;
                }

                switch (config.getTargetType()) {
                    case "model":
                        modelId = config.getTargetId();
                        break;
                    case "prompt":
                        promptIdList.add(config.getTargetId());
                        break;
                    case "tool_mcp":
                        mcpIdList.add(config.getTargetId());
                        break;
                    case "advisor":
                        advisorIdList.add(config.getTargetId());
                        break;
                }
            }

            // 3. 构建AiClientVO对象
            AiClientVO aiClientVO = AiClientVO.builder()
                    .clientId(aiClient.getClientId())
                    .clientName(aiClient.getClientName())
                    .description(aiClient.getDescription())
                    .modelId(modelId)
                    .promptIdList(promptIdList)
                    .mcpIdList(mcpIdList)
                    .advisorIdList(advisorIdList)
                    .build();

            result.add(aiClientVO);
        }

        return result;
    }

    /* 根据 模型ID列表 查询 AI客户端API VO列表 */
    @Override
    public List<AiClientApiVO> queryAiClientApiVOListByModelIds(List<String> modelIdList) {
        if (modelIdList == null || modelIdList.isEmpty()) {
            return List.of();
        }
        List<AiClientApiVO> result = new ArrayList<>();
        Set<String> processedModelIds = new HashSet<>();

        for( String modelId: modelIdList){
            if (processedModelIds.contains(modelId)) {
                continue;
            }
            processedModelIds.add(modelId);

            // 1. 通过modelId查询关联的apiId
            List<AiClientConfig> configs = aiClientConfigDao.queryBySourceTypeAndId(AI_CLIENT_MODEL.getCode(), modelId);
            for (AiClientConfig config: configs) {
                // 2. 通过modelId查询关联的api
                AiClientModel aiClientModel = aiClientModelDao.queryByModelId(config.getTargetId());
                if (aiClientModel != null && aiClientModel.getStatus() == 1) {
                    String apiId = aiClientModel.getApiId();
                    // 3. 通过apiId查询关联的api配置
                    AiClientApi aiClientApi = aiClientApiDao.queryByApiId(apiId);

                    if (aiClientApi != null && aiClientApi.getStatus() == 1) {
                        // 4. 封装返回的VO对象
                        AiClientApiVO apiVO = AiClientApiVO.builder()
                                .apiId(aiClientApi.getApiId())
                                .baseUrl(aiClientApi.getBaseUrl())
                                .apiKey(aiClientApi.getApiKey())
                                .completionsPath(aiClientApi.getCompletionsPath())
                                .embeddingsPath(aiClientApi.getEmbeddingsPath())
                                .build();
                        result.add(apiVO);
                    }

                }
            }
        }
        return result;
    }

    /* 根据 模型ID列表 查询 AI客户端模型 VO列表 */
    @Override
    public List<AiClientModelVO> queryAiClientModelVOListByModelIds(List<String> modelIdList) {
        if (modelIdList == null || modelIdList.isEmpty()) {
            return List.of();
        }
        List<AiClientModelVO> result = new ArrayList<>();

        for( String modelId: modelIdList){
            // 1. 通过modelId查询关联的apiId
            List<AiClientConfig> configs = aiClientConfigDao.queryBySourceTypeAndId(AI_CLIENT_MODEL.getCode(), modelId);
            for (AiClientConfig config: configs) {
                // 2. 通过modelId查询关联的api
                // 2. 通过modelId查询关联的api
                AiClientModel aiClientModel = aiClientModelDao.queryByModelId(config.getTargetId());
                if (aiClientModel != null && aiClientModel.getStatus() == 1) {
                    // 3. 封装返回的VO对象
                    AiClientModelVO aiClientModelVO = AiClientModelVO.builder()
                            .modelId(aiClientModel.getModelId())
                            .apiId(aiClientModel.getApiId())
                            .modelName(aiClientModel.getModelName())
                            .modelType(aiClientModel.getModelType())
                            .build();

                    if (result.stream().noneMatch(vo -> vo.getApiId().equals(aiClientModelVO.getModelId()))) {
                        result.add(aiClientModelVO);
                    }
                }

            }
        }
        return result;
    }

    /* 根据 AgentID 查询 AI客户端工作流VO Map <客户端类型->客户端流配置VO> */
    @Override
    public Map<String, AiAgentClientFlowConfigVO> queryAiAgentClientFlowConfigVOMapByAgentId(String aiAgentId) {
        if (aiAgentId == null || aiAgentId.isEmpty()) {
            return Map.of();
        }

        try {
            // 根据智能体ID查询流程配置列表
            List<AiAgentFlowConfig> flowConfigs = iAiAgentFlowConfigDao.queryByAgentId(aiAgentId);

            if (flowConfigs == null || flowConfigs.isEmpty()) {
                return Map.of();
            }

            // 转换为Map结构，key为clientType，value为AiAgentClientFlowConfigVO
            Map<String, AiAgentClientFlowConfigVO> result = new HashMap<>();

            for (AiAgentFlowConfig flowConfig : flowConfigs) {
                AiAgentClientFlowConfigVO configVO = AiAgentClientFlowConfigVO.builder()
                        .clientId(flowConfig.getClientId())
                        .clientName(flowConfig.getClientName())
                        .clientType( AiAgentClientTypeEnumVO.valueOf(flowConfig.getClientType()))
                        .sequence(flowConfig.getSequence())
                        .stepPrompt(flowConfig.getStepPrompt())
                        .build();

                result.put(flowConfig.getClientType(), configVO);
            }

            return result;
        } catch (NumberFormatException e) {
            log.error("Invalid aiAgentId format: {}", aiAgentId, e);
            return Map.of();
        } catch (Exception e) {
            log.error("Query ai agent client flow config failed, aiAgentId: {}", aiAgentId, e);
            return Map.of();
        }
    }

}

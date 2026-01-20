package cn.bugstack.ai.domain.agent.adapter.repository;

import cn.bugstack.ai.domain.agent.model.valobj.*;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

public interface IAgentRepository {

    /* 根据 客户端ID列表 查询 AI客户端API VO列表 */
    List<AiClientApiVO> queryAiClientApiVOListByClientIds(List<String> clientIdList);

    /* 根据 客户端ID列表 查询 AI客户端模型 VO列表 */
    List<AiClientModelVO> queryAiClientModelVOListByClientIds(List<String> clientIdList);

    /* 根据 客户端ID列表 查询 AI客户端Mcp工具 VO列表 */
    List<AiClientToolMcpVO> queryAiClientToolMcpVOListByClientIds(List<String> clientIdList);

    /* 根据 客户端ID列表 查询 AI客户端系统提示词 VO列表 */
    Map<String, AiClientSystemPromptVO> queryAiClientSystemPromptVOListByClientIds(List<String> clientIdList);

    /* 根据 客户端ID列表 查询 AI客户端顾问 VO列表 */
    List<AiClientAdvisorVO> queryAiClientAdvisorVOListByClientIds(List<String> clientIdList);

    /* 根据 客户端ID列表 查询 AI客户端 VO列表 */
    List<AiClientVO> queryAiClientVOListByClientIds(List<String> clientIdList);

    /* 根据 模型ID列表 查询 AI客户端API VO列表 */
    List<AiClientApiVO> queryAiClientApiVOListByModelIds(List<String> modelIdList);

    /* 根据 模型ID列表 查询 AI客户端模型 VO列表 */
    List<AiClientModelVO> queryAiClientModelVOListByModelIds(List<String> modelIdList);

    /* 根据 AgentID 查询 AI客户端工作流VO Map <客户端类型->客户端流配置VO> */
    Map<String, AiAgentClientFlowConfigVO> queryAiAgentClientFlowConfigVOMapByAgentId(String aiAgentId);
}

package cn.bugstack.ai.domain.agent.model.valobj;

import cn.bugstack.ai.domain.agent.model.valobj.enums.AiAgentClientTypeEnumVO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 客户端流配置值对象
 */
@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AiAgentClientFlowConfigVO {

    /**
     * 智能体ID
     */
    private String agentId;

    /**
     * 客户端ID
     */
    private String clientId;

    /**
     *客户端名称
     */
    private String clientName;

    /**
     *客户端类型
     * DEFAULT、TASK_ANALYZER_CLIENT、PRECISION_EXECUTOR_CLIENT、QUALITY_SUPERVISOR_CLIENT
     */
    private AiAgentClientTypeEnumVO clientType;

    /**
     * 序列号(执行顺序)
     */
    private Integer sequence;

    /**
     * 步骤提示词
     */
    private String stepPrompt;

}

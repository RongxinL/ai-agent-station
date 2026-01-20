package cn.bugstack.ai.domain.agent.model.valobj.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 智能体客户端类型枚举值对象
 */
@Getter
@AllArgsConstructor
@NoArgsConstructor
public enum AiAgentClientTypeEnumVO {
    /**
     * 默认客户端
     */
    DEFAULT("DEFAULT", "默认客户端"),
    /**
     * 任务分析器客户端
     */
    TASK_ANALYZER_CLIENT("TASK_ANALYZER_CLIENT", "任务分析器客户端"),
    /**
     * 精准执行器客户端
     */
    PRECISION_EXECUTOR_CLIENT("PRECISION_EXECUTOR_CLIENT", "精准执行器客户端"),
    /**
     * 质量监督器客户端
     */
    QUALITY_SUPERVISOR_CLIENT("QUALITY_SUPERVISOR_CLIENT", "质量监督器客户端"),
    /**
     * 响应助手客户端
     */
    RESPONSE_ASSISTANT("RESPONSE_ASSISTANT", "响应助手客户端");

    private String code;
    private String desc;
}

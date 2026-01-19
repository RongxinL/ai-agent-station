package cn.bugstack.ai.domain.agent.model.valobj;

import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Data
@Getter
@Setter
@Builder
public class AiClientVO {
    /**
     * 客户端ID
     */
    private String clientId;

    /**
     * 客户端名称
     */
    private String clientName;

    /**
     * 描述
     */
    private String description;

    /**
     * 状态(0:禁用,1:启用)
     */
    private Integer status;

    /**
     * 全局唯一模型ID
     */
    private String modelId;

    /**
     * 系统提示词id列表
     */
    private List<String> promptIdList;
    /**
     * mcp工具id列表
     */
    private List<String> mcpIdList;
    /**
     * 顾问id列表
     */
    private List<String> advisorIdList;


}

package cn.bugstack.ai.api.dto;

/**
 * AutoAgent 请求DTO
 * 自主规划执行
 */
public class AutoAgentRequestDTO {

    private String aiAgentId;

    private String message;

    private String sessionId;

    private Integer maxStep;

}

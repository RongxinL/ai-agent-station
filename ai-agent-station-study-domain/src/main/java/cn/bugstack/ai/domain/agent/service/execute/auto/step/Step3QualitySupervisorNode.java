package cn.bugstack.ai.domain.agent.service.execute.auto.step;

import cn.bugstack.ai.domain.agent.model.entity.AutoAgentExecuteResultEntity;
import cn.bugstack.ai.domain.agent.model.entity.ExecuteCommandEntity;
import cn.bugstack.ai.domain.agent.model.valobj.AiAgentClientFlowConfigVO;
import cn.bugstack.ai.domain.agent.model.valobj.enums.AiAgentClientTypeEnumVO;
import cn.bugstack.ai.domain.agent.model.valobj.enums.AiAgentEnumVO;
import cn.bugstack.ai.domain.agent.service.execute.auto.step.factory.DefaultAutoAgentExecuteStrategyFactory;
import cn.bugstack.wrench.design.framework.tree.StrategyHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import javax.sql.CommonDataSource;
import java.util.Map;

/**
 * 第三阶段：质量监督
 * 评估执行结果质量.识别问题和不足.提供改进建议.决定是否重新执行
 */
@Slf4j
@Service("step3QualitySupervisorNode")
public class Step3QualitySupervisorNode extends AbstractExecuteSupport {

    private final CommonDataSource commonDataSource;

    public Step3QualitySupervisorNode(@Qualifier("mysqlDataSource") CommonDataSource commonDataSource) {
        super();
        this.commonDataSource = commonDataSource;
    }

    @Override
    protected String doApply(ExecuteCommandEntity executeCommandEntity, DefaultAutoAgentExecuteStrategyFactory.DynamicContext dynamicContext) throws Exception {
        log.info("\n🔍 阶段3: 质量监督检查");
        // 1. 从上下文中获取执行结果 构建质量监督提示词
        String executionResult = dynamicContext.getValue("executionResult");
        String supervisionPrompt = String.format("""
                        **用户原始需求:** %s
                        
                        **执行结果:** %s
                        
                        **监督要求:** 
                        请严格评估执行结果是否真正满足了用户的原始需求：
                        1. 检查是否直接回答了用户的问题
                        2. 评估内容的完整性和实用性
                        3. 确认是否提供了用户期望的具体结果（如学习计划、项目列表等）
                        4. 判断是否只是描述过程而没有给出实际答案
                        
                        **输出格式:**
                        需求匹配度: [执行结果与用户原始需求的匹配程度分析]
                        内容完整性: [内容是否完整、具体、实用]
                        问题识别: [发现的问题和不足，特别是是否偏离了用户真正的需求]
                        改进建议: [具体的改进建议，确保能直接满足用户需求]
                        质量评分: [1-10分的质量评分]
                        是否通过: [PASS/FAIL/OPTIMIZE]
                        """, executeCommandEntity.getMessage(),
                        executionResult);

        // 2. 获取用于 质量监督检查 的对话客户端
        Map<String, AiAgentClientFlowConfigVO> aiAgentClientFlowConfigVOMap = dynamicContext.getAiAgentClientFlowConfigVOMap();
        AiAgentClientFlowConfigVO aiAgentClientFlowConfigVO = aiAgentClientFlowConfigVOMap.get(AiAgentClientTypeEnumVO.QUALITY_SUPERVISOR_CLIENT.getCode());
        ChatClient qualitySupervisorClient = getBean(
                AiAgentEnumVO.AI_CLIENT.getBeanName(aiAgentClientFlowConfigVO.getClientId())
        );

        // 3. 执行任务并获取结果
        String supervisionResult = qualitySupervisorClient
                .prompt(supervisionPrompt)
                .advisors(a -> a
                        .param(CHAT_MEMORY_CONVERSATION_ID_KEY, executeCommandEntity.getSessionId())
                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 1024))
                .call().content();

        parseSupervisionResult(dynamicContext, supervisionResult, executeCommandEntity.getSessionId());

        // 4. 根据监督结果决定是否需要重新执行
        String currentTask = "";
        if (supervisionResult.contains("是否通过: FAIL")) {
            log.info("❌ 质量检查未通过，需要重新执行");
            currentTask = "根据质量监督的建议重新执行任务";
        } else if (supervisionResult.contains("是否通过: OPTIMIZE")) {
            log.info("🔧 质量检查建议优化，继续改进");
            currentTask = "根据质量监督的建议优化执行结果";
        } else {
            log.info("✅ 质量检查通过");
        }

        // 4. 将 监督结果 保存到动态上下文
        dynamicContext.setValue("supervisionResult", supervisionResult);

        // 5. 更新执行历史
        String stepSummary = String.format("""
                        === 第 %d 步完整记录 ===
                        【分析阶段】%s
                        【执行阶段】%s
                        【监督阶段】%s
                        """, dynamicContext.getStep(),
                dynamicContext.getValue("analysisResult") , executionResult, supervisionResult);
        dynamicContext.getExecutionHistory().append(stepSummary);

        // 6. 增加执行步骤计数
        dynamicContext.setStep(dynamicContext.getStep() + 1);

        // 7. 如果任务已经完成 或者 达到最大步数 则 进入总结阶段
        if (currentTask.isEmpty() || dynamicContext.getStep() >= dynamicContext.getMaxStep()) {
            log.info("\n✅ 任务已完成 或 达到最大步数");
            dynamicContext.setCompleted(true);
        }

        // 8. 否则继续下一轮执行 返回任务分析节点
        return router(executeCommandEntity, dynamicContext);
    }

    @Override
    public StrategyHandler<ExecuteCommandEntity, DefaultAutoAgentExecuteStrategyFactory.DynamicContext, String> get(ExecuteCommandEntity executeCommandEntity, DefaultAutoAgentExecuteStrategyFactory.DynamicContext dynamicContext) throws Exception {
        // 1. 如果任务已经完成 或者 达到最大步数 则 进入总结阶段
        if( dynamicContext.isCompleted() || dynamicContext.getStep() >= dynamicContext.getMaxStep()){
            return getBean("step4LogExecutionSummaryNode");
        }
        // 2. 否则流转到 任务分析节点
        return getBean("Step1AnalyzerNode");
    }

    /**
     * 解析监督结果
     */
    private void parseSupervisionResult(DefaultAutoAgentExecuteStrategyFactory.DynamicContext dynamicContext,
                                        String supervisionResult, String sessionId) {
        log.info("\n🔍 === 第 {} 步监督结果 ===", dynamicContext.getStep());

        String[] lines = supervisionResult.split("\n");
        String currentSection = "";
        StringBuilder sectionContent = new StringBuilder(); // 分析的内容

        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;

            if (line.contains("质量评估:")) {
                // 发送上一个section的内容
                sendSupervisionSubResult(dynamicContext, currentSection,sectionContent.toString(), sessionId);
                sectionContent = new StringBuilder();
                currentSection = "supervision_assessment";
                log.info("\n📊 质量评估:");
                continue;
            } else if (line.contains("问题识别:")) {
                // 发送上一个section的内容
                sendSupervisionSubResult(dynamicContext, currentSection,sectionContent.toString(), sessionId);
                sectionContent = new StringBuilder();
                currentSection = "supervision_issues";
                log.info("\n⚠️ 问题识别:");
                continue;
            } else if (line.contains("改进建议:")) {
                // 发送上一个section的内容
                sendSupervisionSubResult(dynamicContext, currentSection,sectionContent.toString(), sessionId);
                sectionContent = new StringBuilder();
                currentSection = "supervision_suggestions";
                log.info("\n💡 改进建议:");
                continue;
            } else if (line.contains("质量评分:")) {
                // 发送上一个section的内容
                sendSupervisionSubResult(dynamicContext, currentSection,sectionContent.toString(), sessionId);
                sectionContent = new StringBuilder();
                currentSection = "supervision_score";
                String score = line.substring(line.indexOf(":") + 1).trim();
                log.info("\n📊 质量评分: {}", score);
                sectionContent.append(score);
                continue;
            } else if (line.contains("是否通过:")) {
                // 发送上一个section的内容
                sendSupervisionSubResult(dynamicContext, currentSection,sectionContent.toString(), sessionId);
                sectionContent = new StringBuilder();
                currentSection = "pass";
                String status = line.substring(line.indexOf(":") + 1).trim();
                if (status.equals("PASS")) {
                    log.info("\n✅ 检查结果: 通过");
                } else if (status.equals("FAIL")) {
                    log.info("\n❌ 检查结果: 未通过");
                } else {
                    log.info("\n🔧 检查结果: 需要优化");
                }
                sectionContent.append(status);
                continue;
            }

            // 收集当前部分的内容
            if (!currentSection.isEmpty()) {
                if (!sectionContent.isEmpty()) {
                    sectionContent.append("\n");
                }
                sectionContent.append(line);
            }

            switch (currentSection) {
                case "supervision_assessment":
                    log.info("   📋 {}", line);
                    break;
                case "supervision_issues":
                    log.info("   ⚠️ {}", line);
                    break;
                case "supervision_suggestions":
                    log.info("   💡 {}", line);
                    break;
                default:
                    log.info("   📝 {}", line);
                    break;
            }
        }

        // 发送最后一个部分的内容
        sendSupervisionSubResult(dynamicContext, currentSection, sectionContent.toString(), sessionId);

        // 发送完整的监督结果
        sendSupervisionResult(dynamicContext, supervisionResult, sessionId);
    }

    /**
     * 发送监督结果到流式输出
     */
    private void sendSupervisionResult(DefaultAutoAgentExecuteStrategyFactory.DynamicContext dynamicContext,
                                     String supervisionResult, String sessionId) {
        AutoAgentExecuteResultEntity result = AutoAgentExecuteResultEntity.createSupervisionResult(
                dynamicContext.getStep(), supervisionResult, sessionId);
        sendSseResult(dynamicContext, result);
    }

    /**
     * 发送监督阶段细分结果 到 流式输出
     * @param dynamicContext
     * @param subType
     * @param content
     * @param sessionId
     */
    private void sendSupervisionSubResult(DefaultAutoAgentExecuteStrategyFactory.DynamicContext dynamicContext,
                                          String subType, String content, String sessionId) {
        if(!subType.isEmpty() && !content.isEmpty()){
            AutoAgentExecuteResultEntity supervisionSubResult = AutoAgentExecuteResultEntity.createSupervisionSubResult(
                    dynamicContext.getStep(), subType, content, sessionId);
            sendSseResult(dynamicContext, supervisionSubResult);
        }
    }


    /**
     * 提取下一步任务
     */
    private String extractNextTask(String analysisResult, String executionResult, String currentTask) {
        // 从分析结果中提取下一步策略
        String[] analysisLines = analysisResult.split("\n");
        for (String line : analysisLines) {
            if (line.contains("下一步策略:") && analysisLines.length > 1) {
                // 获取策略内容的下一行
                for (int i = 0; i < analysisLines.length - 1; i++) {
                    if (analysisLines[i].contains("下一步策略:") && !analysisLines[i + 1].trim().isEmpty()) {
                        String nextTask = analysisLines[i + 1].trim();
                        log.info("\n🎯 下一步任务: {}", nextTask);
                        return nextTask;
                    }
                }
            }
        }

        // 如果分析结果中没有找到，从执行结果中提取
        String[] executionLines = executionResult.split("\n");
        for (String line : executionLines) {
            if (line.contains("下一步") && !line.trim().isEmpty()) {
                String nextTask = line.trim();
                log.info("\n🎯 下一步任务: {}", nextTask);
                return nextTask;
            }
        }

        // 默认继续当前任务
        log.info("\n🔄 继续当前任务");
        return currentTask;
    }
}

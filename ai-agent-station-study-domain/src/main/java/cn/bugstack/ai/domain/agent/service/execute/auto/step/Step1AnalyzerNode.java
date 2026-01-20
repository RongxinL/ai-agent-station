package cn.bugstack.ai.domain.agent.service.execute.auto.step;

import cn.bugstack.ai.domain.agent.model.entity.AutoAgentExecuteResultEntity;
import cn.bugstack.ai.domain.agent.model.entity.ExecuteCommandEntity;
import cn.bugstack.ai.domain.agent.model.valobj.AiAgentClientFlowConfigVO;
import cn.bugstack.ai.domain.agent.model.valobj.enums.AiAgentClientTypeEnumVO;
import cn.bugstack.ai.domain.agent.model.valobj.enums.AiAgentEnumVO;
import cn.bugstack.ai.domain.agent.service.execute.auto.step.factory.DefaultAutoAgentExecuteStrategyFactory;
import cn.bugstack.wrench.design.framework.tree.StrategyHandler;
import com.alibaba.fastjson.JSON;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 任务分析节点
 * 1. 分析任务状态，评估执行进度
 * 2. 制定下一步策略
 * 3. 检查是否完成
 */
@Slf4j
@Service("step1AnalyzerNode")
public class Step1AnalyzerNode extends AbstractExecuteSupport {

    @Override
    protected String doApply(ExecuteCommandEntity executeCommandEntity, DefaultAutoAgentExecuteStrategyFactory.DynamicContext dynamicContext) throws Exception {
        log.info("\n🎯 === 执行第 {} 步 ===", dynamicContext.getStep());

        log.info("\n📊 阶段1: 任务状态分析");
        // 1. 构建prompt
        // todo 优化prompt
        String analysisPrompt = String.format("""
                        **原始用户需求:** %s
                        
                        **当前执行步骤:** 第 %d 步 (最大 %d 步)
                        
                        **历史执行记录:**
                        %s
                        
                        **当前任务:** %s
                        
                        **分析要求:**
                        请深入分析用户的具体需求，制定明确的执行策略：
                        1. 理解用户真正想要什么（如：具体的学习计划、项目列表、技术方案等）
                        2. 分析需要哪些具体的执行步骤（如：搜索信息、检索项目、生成内容等）
                        3. 制定能够产生实际结果的执行策略
                        4. 确保策略能够直接回答用户的问题
                        
                        **输出格式要求:**
                        任务状态分析: [当前任务完成情况的详细分析]
                        执行历史评估: [对已完成工作的质量和效果评估]
                        下一步策略: [具体的执行计划，包括需要调用的工具和生成的内容]
                        完成度评估: [0-100]%%
                        任务状态: [CONTINUE/COMPLETED]
                        """,
                executeCommandEntity.getMessage(),
                dynamicContext.getStep(),
                dynamicContext.getMaxStep(),
                dynamicContext.getExecutionHistory().length() > 0 ? dynamicContext.getExecutionHistory().toString() : "[首次执行]",
                dynamicContext.getCurrentTask()
        );

        // 2. 获取任务分析客户端配置
        Map<String, AiAgentClientFlowConfigVO> aiAgentClientFlowConfigVOMap = dynamicContext.getAiAgentClientFlowConfigVOMap();
        AiAgentClientFlowConfigVO aiAgentClientFlowConfigVO = aiAgentClientFlowConfigVOMap.get(AiAgentClientTypeEnumVO.TASK_ANALYZER_CLIENT.getCode());

        // 3. 获取对话客户端
        ChatClient taskAnalyzerClient = getBean(AiAgentEnumVO.AI_CLIENT.getBeanName(aiAgentClientFlowConfigVO.getClientId()));

        // 4. 获取任务分析结果
        String analysisResult = taskAnalyzerClient
                .prompt(analysisPrompt)
                .advisors(a -> a
                        .param(CHAT_MEMORY_CONVERSATION_ID_KEY, executeCommandEntity.getSessionId())
                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 1024))
                .call().content();

        assert analysisResult != null;
        parseAnalysisResult(dynamicContext, analysisResult, executeCommandEntity.getSessionId());

        // 4. 更新 动态上下文
        dynamicContext.setValue("analysisResult", analysisResult);

        // 5. 检查是否已经完成
        if (analysisResult.contains("任务状态: COMPLETED") ||
                analysisResult.contains("完成度评估: 100%")) {
            dynamicContext.setCompleted(true);
            log.info("✅ 任务分析显示已完成！");
            return router(executeCommandEntity, dynamicContext);
        }

        return router(executeCommandEntity, dynamicContext);
    }

    @Override
    public StrategyHandler<ExecuteCommandEntity, DefaultAutoAgentExecuteStrategyFactory.DynamicContext, String> get(ExecuteCommandEntity executeCommandEntity, DefaultAutoAgentExecuteStrategyFactory.DynamicContext dynamicContext) throws Exception {
        // 1. 如果任务已经完成 或者 达到最大步数 则 进入总结阶段
        if( dynamicContext.isCompleted() || dynamicContext.getStep() >= dynamicContext.getMaxStep()){
            return getBean("step4LogExecutionSummaryNode");
        }
        // 2. 否则流转到精准执行节点
        return getBean("step2PrecisionExecutorNode");
    }

    /**
     * 解析任务分析结果
     */
    private void parseAnalysisResult(DefaultAutoAgentExecuteStrategyFactory.DynamicContext dynamicContext, String analysisResult, String sessionId) {
        int step = dynamicContext.getStep();
        log.info("\n📊 === 第 {} 步分析结果 ===", step);

        String[] lines = analysisResult.split("\n");
        String currentSection = "";     // 分析的维度：任务状态、执行历史、下一步策略、完成度评估
        StringBuilder sectionContent = new StringBuilder(); // 分析的内容

        // 按行遍历分析结果
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;

            if (line.contains("任务状态分析:")) {
                // 发送上一个section的内容
                sendAnalysisSubResult(dynamicContext, currentSection,sectionContent.toString(), sessionId);
                sectionContent = new StringBuilder();
                currentSection = "analysis_status";
                log.info("\n🎯 任务状态分析:");
                continue;
            } else if (line.contains("执行历史评估:")) {
                // 发送上一个section的内容
                sendAnalysisSubResult(dynamicContext, currentSection,sectionContent.toString(), sessionId);
                sectionContent = new StringBuilder();
                currentSection = "analysis_history";
                log.info("\n📈 执行历史评估:");
                continue;
            } else if (line.contains("下一步策略:")) {
                // 发送上一个section的内容
                sendAnalysisSubResult(dynamicContext, currentSection,sectionContent.toString(), sessionId);
                sectionContent = new StringBuilder();
                currentSection = "analysis_strategy";
                log.info("\n🚀 下一步策略:");
                continue;
            } else if (line.contains("完成度评估:")) {
                // 发送上一个section的内容
                sendAnalysisSubResult(dynamicContext, currentSection,sectionContent.toString(), sessionId);
                sectionContent = new StringBuilder();
                currentSection = "analysis_progress";
                String progress = line.substring(line.indexOf(":") + 1).trim();
                log.info("\n📊 完成度评估: {}", progress);
                continue;
            } else if (line.contains("任务状态:")) {
                // 发送上一个section的内容
                sendAnalysisSubResult(dynamicContext, currentSection,sectionContent.toString(), sessionId);
                sectionContent = new StringBuilder();
                currentSection = "analysis_task_status";
                String status = line.substring(line.indexOf(":") + 1).trim();
                if (status.equals("COMPLETED")) {
                    log.info("\n✅ 任务状态: 已完成");
                } else {
                    log.info("\n🔄 任务状态: 继续执行");
                }
                sectionContent.append(line).append("\n");
                continue;
            }

            // 收集当前section的内容
            if (!currentSection.isEmpty()) {
                sectionContent.append(line).append("\n");
                switch (currentSection) {
                    case "analysis_status":
                        log.info("   📋 {}", line);
                        break;
                    case "analysis_history":
                        log.info("   📊 {}", line);
                        break;
                    case "analysis_strategy":
                        log.info("   🎯 {}", line);
                        break;
                    default:
                        log.info("   📝 {}", line);
                        break;
                }
            }
        }

        // 发送最后一个section的内容
        sendAnalysisSubResult(dynamicContext, currentSection,sectionContent.toString(), sessionId);
    }

    /**
     * 发送分析阶段细分结果 到 流式输出
     * @param dynamicContext
     * @param subType 子类型标识，用于前端细粒度展示
     * @param content 数据内容
     * @param sessionId 会话ID
     */
    private void sendAnalysisSubResult(DefaultAutoAgentExecuteStrategyFactory.DynamicContext dynamicContext,
                                       String subType, String content, String sessionId) {
        if(!subType.isEmpty() && !content.isEmpty()){
            AutoAgentExecuteResultEntity analysisSubResult = AutoAgentExecuteResultEntity.createAnalysisSubResult(
                    dynamicContext.getStep(), subType, content, sessionId);
            sendSseResult(dynamicContext, analysisSubResult);
        }


    }


}

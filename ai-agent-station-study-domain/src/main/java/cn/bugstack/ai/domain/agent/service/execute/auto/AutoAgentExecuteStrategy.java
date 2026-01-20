package cn.bugstack.ai.domain.agent.service.execute.auto;

import cn.bugstack.ai.domain.agent.model.entity.ExecuteCommandEntity;
import cn.bugstack.ai.domain.agent.service.execute.IExecuteStrategy;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;

/**
 * Agent 自动执行策略
 */
public class AutoAgentExecuteStrategy implements IExecuteStrategy {

    @Override
    public void execute(ExecuteCommandEntity requestParameter, ResponseBodyEmitter responseBodyEmitter) throws Exception {

    }

}

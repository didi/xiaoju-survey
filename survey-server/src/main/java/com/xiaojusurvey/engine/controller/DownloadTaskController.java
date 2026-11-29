package com.xiaojusurvey.engine.controller;

import com.xiaojusurvey.engine.common.constants.RespErrorCode;
import com.xiaojusurvey.engine.common.entity.user.User;
import com.xiaojusurvey.engine.common.exception.ServiceException;
import com.xiaojusurvey.engine.common.rpc.RpcResult;
import com.xiaojusurvey.engine.common.util.RpcResultUtil;
import com.xiaojusurvey.engine.core.survey.DownloadTaskService;
import com.xiaojusurvey.engine.core.survey.param.CreateDownloadTaskParam;
import com.xiaojusurvey.engine.core.survey.param.DownloadTaskIdParam;
import com.xiaojusurvey.engine.core.survey.param.DownloadTaskListParam;
import com.xiaojusurvey.engine.core.survey.vo.DownloadTaskListVO;
import com.xiaojusurvey.engine.core.survey.vo.DownloadTaskVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.Map;

/**
 * @Description: 下载任务Controller
 */
@RequestMapping("/api/downloadTask")
@RestController
@Slf4j
public class DownloadTaskController {

    @Resource
    private DownloadTaskService downloadTaskService;

    /**
     * 创建下载任务
     */
    @PostMapping("/createTask")
    public RpcResult<Map<String, String>> createTask(@Validated @RequestBody CreateDownloadTaskParam param,
                                                     HttpServletRequest request) {
        User user = (User) request.getAttribute("user");
        log.info("[createTask] 创建下载任务, surveyId={}, isMasked={}", param.getSurveyId(), param.getIsMasked());
        String taskId = downloadTaskService.createDownloadTask(param, user.getId(), user.getUsername());
        downloadTaskService.processDownloadTask(taskId);
        Map<String, String> data = new HashMap<>(1);
        data.put("taskId", taskId);
        return RpcResultUtil.createSuccessResult(data);
    }

    /**
     * 获取下载任务列表
     */
    @GetMapping("/getDownloadTaskList")
    public RpcResult<DownloadTaskListVO> getDownloadTaskList(@Validated DownloadTaskListParam param,
                                                             HttpServletRequest request) {
        User user = (User) request.getAttribute("user");
        DownloadTaskListVO result = downloadTaskService.getDownloadTaskList(user.getId(), param);
        return RpcResultUtil.createSuccessResult(result);
    }

    /**
     * 获取单个下载任务
     */
    @GetMapping("/getDownloadTask")
    public RpcResult<DownloadTaskVO> getDownloadTask(@Validated DownloadTaskIdParam param,
                                                     HttpServletRequest request) {
        User user = (User) request.getAttribute("user");
        DownloadTaskVO taskInfo = downloadTaskService.getDownloadTaskById(param.getTaskId());
        if (taskInfo == null) {
            return RpcResultUtil.createFailedResult(RespErrorCode.PARAMETER_ERROR.getCode(), "任务不存在");
        }
        checkOwner(taskInfo.getCreatorId(), user);
        return RpcResultUtil.createSuccessResult(taskInfo);
    }

    /**
     * 删除单个下载任务
     */
    @PostMapping("/deleteDownloadTask")
    public RpcResult<Boolean> deleteDownloadTask(@Validated @RequestBody DownloadTaskIdParam param,
                                                 HttpServletRequest request) {
        User user = (User) request.getAttribute("user");
        log.info("[deleteDownloadTask] 删除下载任务, taskId={}", param.getTaskId());
        DownloadTaskVO taskInfo = downloadTaskService.getDownloadTaskById(param.getTaskId());
        if (taskInfo == null) {
            return RpcResultUtil.createFailedResult(RespErrorCode.PARAMETER_ERROR.getCode(), "任务不存在");
        }
        checkOwner(taskInfo.getCreatorId(), user);
        boolean deleted = downloadTaskService.deleteDownloadTask(param.getTaskId(), user.getUsername(), user.getId());
        return RpcResultUtil.createSuccessResult(deleted);
    }

    /**
     * 校验任务归属，仅创建人可操作
     */
    private void checkOwner(String creatorId, User user) {
        if (!user.getId().equals(creatorId)) {
            throw new ServiceException(RespErrorCode.AUTHENTICATION_FAILED.getMessage(),
                    RespErrorCode.AUTHENTICATION_FAILED.getCode());
        }
    }
}

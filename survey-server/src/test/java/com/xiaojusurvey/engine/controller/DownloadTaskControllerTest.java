package com.xiaojusurvey.engine.controller;

import com.xiaojusurvey.engine.common.entity.user.User;
import com.xiaojusurvey.engine.common.exception.ServiceException;
import com.xiaojusurvey.engine.common.rpc.RpcResult;
import com.xiaojusurvey.engine.core.survey.DownloadTaskService;
import com.xiaojusurvey.engine.core.survey.param.CreateDownloadTaskParam;
import com.xiaojusurvey.engine.core.survey.param.DownloadTaskIdParam;
import com.xiaojusurvey.engine.core.survey.param.DownloadTaskListParam;
import com.xiaojusurvey.engine.core.survey.vo.DownloadTaskListVO;
import com.xiaojusurvey.engine.core.survey.vo.DownloadTaskVO;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

import java.util.ArrayList;
import java.util.Map;

/**
 * 下载任务controller单元测试
 */
@RunWith(SpringJUnit4ClassRunner.class)
public class DownloadTaskControllerTest {

    @InjectMocks
    private DownloadTaskController downloadTaskController;

    @Mock
    private DownloadTaskService downloadTaskService;

    private MockHttpServletRequest request;

    private User user;

    @Before
    public void init() {
        MockitoAnnotations.initMocks(this);
        request = new MockHttpServletRequest();
        user = new User();
        user.setId("123");
        user.setUsername("maple");
        request.setAttribute("user", user);
    }

    @Test
    public void createTask() {
        Mockito.when(downloadTaskService.createDownloadTask(Mockito.any(), Mockito.eq("123"), Mockito.eq("maple")))
                .thenReturn("taskId1");
        CreateDownloadTaskParam param = new CreateDownloadTaskParam();
        param.setSurveyId("survey1");
        param.setIsMasked(false);
        RpcResult<Map<String, String>> result = downloadTaskController.createTask(param, request);
        Assert.assertTrue(result.getSuccess());
        Assert.assertEquals("taskId1", result.getData().get("taskId"));
        Mockito.verify(downloadTaskService).processDownloadTask("taskId1");
    }

    @Test
    public void getDownloadTaskList() {
        DownloadTaskListVO vo = new DownloadTaskListVO();
        vo.setTotal(0L);
        vo.setList(new ArrayList<>());
        Mockito.when(downloadTaskService.getDownloadTaskList(Mockito.eq("123"), Mockito.any(DownloadTaskListParam.class)))
                .thenReturn(vo);
        RpcResult<DownloadTaskListVO> result = downloadTaskController.getDownloadTaskList(new DownloadTaskListParam(), request);
        Assert.assertTrue(result.getSuccess());
        Assert.assertEquals(Long.valueOf(0L), result.getData().getTotal());
    }

    @Test
    public void getDownloadTaskNotFound() {
        Mockito.when(downloadTaskService.getDownloadTaskById("t1")).thenReturn(null);
        DownloadTaskIdParam param = new DownloadTaskIdParam();
        param.setTaskId("t1");
        RpcResult<DownloadTaskVO> result = downloadTaskController.getDownloadTask(param, request);
        Assert.assertFalse(result.getSuccess());
    }

    @Test
    public void getDownloadTaskNoPermission() {
        DownloadTaskVO vo = new DownloadTaskVO();
        vo.setCreatorId("other");
        Mockito.when(downloadTaskService.getDownloadTaskById("t1")).thenReturn(vo);
        DownloadTaskIdParam param = new DownloadTaskIdParam();
        param.setTaskId("t1");
        try {
            downloadTaskController.getDownloadTask(param, request);
            Assert.fail("非创建人应抛出ServiceException");
        } catch (ServiceException e) {
            // 预期异常
        }
    }

    @Test
    public void getDownloadTaskSuccess() {
        DownloadTaskVO vo = new DownloadTaskVO();
        vo.setTaskId("t1");
        vo.setCreatorId("123");
        Mockito.when(downloadTaskService.getDownloadTaskById("t1")).thenReturn(vo);
        DownloadTaskIdParam param = new DownloadTaskIdParam();
        param.setTaskId("t1");
        RpcResult<DownloadTaskVO> result = downloadTaskController.getDownloadTask(param, request);
        Assert.assertTrue(result.getSuccess());
        Assert.assertEquals("t1", result.getData().getTaskId());
    }

    @Test
    public void deleteDownloadTask() {
        DownloadTaskVO vo = new DownloadTaskVO();
        vo.setCreatorId("123");
        Mockito.when(downloadTaskService.getDownloadTaskById("t1")).thenReturn(vo);
        Mockito.when(downloadTaskService.deleteDownloadTask("t1", "maple", "123")).thenReturn(true);
        DownloadTaskIdParam param = new DownloadTaskIdParam();
        param.setTaskId("t1");
        RpcResult<Boolean> result = downloadTaskController.deleteDownloadTask(param, request);
        Assert.assertTrue(result.getSuccess());
        Assert.assertTrue(result.getData());
    }
}

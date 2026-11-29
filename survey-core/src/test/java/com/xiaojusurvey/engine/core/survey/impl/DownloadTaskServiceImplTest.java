package com.xiaojusurvey.engine.core.survey.impl;

import com.xiaojusurvey.engine.common.entity.survey.DownloadTask;
import com.xiaojusurvey.engine.common.entity.survey.SurveyPublish;
import com.xiaojusurvey.engine.common.enums.DownloadTaskStatusEnum;
import com.xiaojusurvey.engine.common.exception.ServiceException;
import com.xiaojusurvey.engine.core.survey.DataStatisticService;
import com.xiaojusurvey.engine.core.survey.SurveyPublishService;
import com.xiaojusurvey.engine.core.survey.param.CreateDownloadTaskParam;
import com.xiaojusurvey.engine.core.survey.param.DownloadTaskListParam;
import com.xiaojusurvey.engine.core.survey.vo.DownloadTaskListVO;
import com.xiaojusurvey.engine.core.survey.vo.DownloadTaskVO;
import com.xiaojusurvey.engine.extensions.file.service.FileService;
import com.xiaojusurvey.engine.repository.MongoRepository;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 下载任务service单元测试
 */
@RunWith(SpringJUnit4ClassRunner.class)
public class DownloadTaskServiceImplTest {

    @InjectMocks
    private DownloadTaskServiceImpl downloadTaskService;

    @Mock
    private MongoRepository mongoRepository;

    @Mock
    private SurveyPublishService surveyPublishService;

    @Mock
    private DataStatisticService dataStatisticService;

    @Mock
    private FileService fileService;

    @Before
    public void init() {
        MockitoAnnotations.initMocks(this);
    }

    @Test
    public void createDownloadTaskSurveyNotPublished() {
        Mockito.when(surveyPublishService.getByPageId("survey1")).thenReturn(null);
        CreateDownloadTaskParam param = new CreateDownloadTaskParam();
        param.setSurveyId("survey1");
        try {
            downloadTaskService.createDownloadTask(param, "123", "maple");
            Assert.fail("问卷未发布应抛出ServiceException");
        } catch (ServiceException e) {
            // 预期异常
        }
    }

    @Test
    public void createDownloadTaskNotMasked() {
        SurveyPublish publish = new SurveyPublish();
        publish.setTitle("标题");
        publish.setSurveyPath("path1");
        Mockito.when(surveyPublishService.getByPageId("survey1")).thenReturn(publish);
        Mockito.when(mongoRepository.save(Mockito.any(DownloadTask.class))).thenAnswer(invocation -> {
            DownloadTask task = invocation.getArgument(0);
            task.setId("taskId1");
            return task;
        });
        CreateDownloadTaskParam param = new CreateDownloadTaskParam();
        param.setSurveyId("survey1");
        param.setIsMasked(false);
        String taskId = downloadTaskService.createDownloadTask(param, "123", "maple");
        Assert.assertEquals("taskId1", taskId);
        // 校验落库内容
        org.mockito.ArgumentCaptor<DownloadTask> captor = org.mockito.ArgumentCaptor.forClass(DownloadTask.class);
        Mockito.verify(mongoRepository).save(captor.capture());
        DownloadTask saved = captor.getValue();
        Assert.assertEquals(DownloadTaskStatusEnum.WAITING.getStatus(), saved.getStatus());
        Assert.assertTrue(saved.getFilename().contains("原回收数据"));
        Assert.assertEquals("path1", saved.getSurveyPath());
    }

    @Test
    public void createDownloadTaskMasked() {
        SurveyPublish publish = new SurveyPublish();
        publish.setTitle("标题");
        publish.setSurveyPath("path1");
        Mockito.when(surveyPublishService.getByPageId("survey1")).thenReturn(publish);
        Mockito.when(mongoRepository.save(Mockito.any(DownloadTask.class))).thenAnswer(invocation -> {
            DownloadTask task = invocation.getArgument(0);
            task.setId("taskId2");
            return task;
        });
        CreateDownloadTaskParam param = new CreateDownloadTaskParam();
        param.setSurveyId("survey1");
        param.setIsMasked(true);
        downloadTaskService.createDownloadTask(param, "123", "maple");
        org.mockito.ArgumentCaptor<DownloadTask> captor = org.mockito.ArgumentCaptor.forClass(DownloadTask.class);
        Mockito.verify(mongoRepository).save(captor.capture());
        Assert.assertTrue(captor.getValue().getFilename().contains("脱敏回收数据"));
    }

    @Test
    public void getDownloadTaskListEmpty() {
        Mockito.when(mongoRepository.count(Mockito.any(), Mockito.eq(DownloadTask.class))).thenReturn(0L);
        Mockito.when(mongoRepository.page(Mockito.any(), Mockito.anyInt(), Mockito.anyInt(), Mockito.eq(DownloadTask.class)))
                .thenReturn(new ArrayList<>());
        DownloadTaskListVO vo = downloadTaskService.getDownloadTaskList("123", new DownloadTaskListParam());
        Assert.assertEquals(Long.valueOf(0L), vo.getTotal());
        Assert.assertTrue(vo.getList().isEmpty());
    }

    @Test
    public void getDownloadTaskListFormat() {
        DownloadTask task = new DownloadTask();
        task.setId("t1");
        task.setStatus(DownloadTaskStatusEnum.SUCCEED.getStatus());
        task.setFilename("f.xlsx");
        task.setUrl("http://x/f.xlsx");
        task.setFileSize("2048");
        task.setCreateDate(0L);
        List<DownloadTask> list = Collections.singletonList(task);
        Mockito.when(mongoRepository.count(Mockito.any(), Mockito.eq(DownloadTask.class))).thenReturn(1L);
        Mockito.when(mongoRepository.page(Mockito.any(), Mockito.anyInt(), Mockito.anyInt(), Mockito.eq(DownloadTask.class)))
                .thenReturn(list);
        DownloadTaskListVO vo = downloadTaskService.getDownloadTaskList("123", new DownloadTaskListParam());
        Assert.assertEquals(Long.valueOf(1L), vo.getTotal());
        Assert.assertEquals("2 KB", vo.getList().get(0).getFileSize());
        Assert.assertNotNull(vo.getList().get(0).getCreatedAt());
    }

    @Test
    public void getDownloadTaskByIdNotFound() {
        Mockito.when(mongoRepository.findById("t1", DownloadTask.class)).thenReturn(null);
        DownloadTaskVO vo = downloadTaskService.getDownloadTaskById("t1");
        Assert.assertNull(vo);
    }

    @Test
    public void getDownloadTaskByIdSuccess() {
        DownloadTask task = new DownloadTask();
        task.setId("t1");
        task.setSurveyId("survey1");
        task.setCreatorId("123");
        Mockito.when(mongoRepository.findById("t1", DownloadTask.class)).thenReturn(task);
        DownloadTaskVO vo = downloadTaskService.getDownloadTaskById("t1");
        Assert.assertEquals("t1", vo.getTaskId());
        Assert.assertEquals("survey1", vo.getSurveyId());
    }

    @Test
    public void getDownloadTaskByIdDeleted() {
        DownloadTask task = new DownloadTask();
        task.setId("t1");
        task.setIsDeleted(true);
        Mockito.when(mongoRepository.findById("t1", DownloadTask.class)).thenReturn(task);
        DownloadTaskVO vo = downloadTaskService.getDownloadTaskById("t1");
        Assert.assertNull(vo);
    }

    @Test
    public void deleteDownloadTask() {
        DownloadTask task = new DownloadTask();
        task.setId("t1");
        Mockito.when(mongoRepository.findAndModify(Mockito.any(), Mockito.any(), Mockito.eq(DownloadTask.class)))
                .thenReturn(task);
        boolean deleted = downloadTaskService.deleteDownloadTask("t1", "maple", "123");
        Assert.assertTrue(deleted);
        Mockito.verify(mongoRepository).findAndModify(Mockito.any(), Mockito.any(), Mockito.eq(DownloadTask.class));
    }

    @Test
    public void deleteDownloadTaskNotFoundOrAlreadyDeleted() {
        Mockito.when(mongoRepository.findAndModify(Mockito.any(), Mockito.any(), Mockito.eq(DownloadTask.class)))
                .thenReturn(null);
        boolean deleted = downloadTaskService.deleteDownloadTask("t1", "maple", "123");
        Assert.assertFalse(deleted);
    }
}

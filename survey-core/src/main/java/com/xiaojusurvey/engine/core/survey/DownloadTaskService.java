package com.xiaojusurvey.engine.core.survey;

import com.xiaojusurvey.engine.core.survey.param.CreateDownloadTaskParam;
import com.xiaojusurvey.engine.core.survey.param.DownloadTaskListParam;
import com.xiaojusurvey.engine.core.survey.vo.DownloadTaskListVO;
import com.xiaojusurvey.engine.core.survey.vo.DownloadTaskVO;

/**
 * @Description: 下载任务Service
 */
public interface DownloadTaskService {

    /**
     * 创建下载任务
     *
     * @param param     创建参数
     * @param creatorId 创建人ID
     * @param creator   创建人
     * @return 任务id
     */
    String createDownloadTask(CreateDownloadTaskParam param, String creatorId, String creator);

    /**
     * 获取下载任务列表
     *
     * @param creatorId 创建人ID
     * @param param     分页参数
     * @return 任务列表
     */
    DownloadTaskListVO getDownloadTaskList(String creatorId, DownloadTaskListParam param);

    /**
     * 根据任务id获取下载任务
     *
     * @param taskId 任务id
     * @return 任务信息
     */
    DownloadTaskVO getDownloadTaskById(String taskId);

    /**
     * 删除下载任务（逻辑删除）
     *
     * @param taskId     任务id
     * @param operator   操作人
     * @param operatorId 操作人ID
     * @return 是否删除成功
     */
    boolean deleteDownloadTask(String taskId, String operator, String operatorId);

    /**
     * 将任务加入执行队列，异步串行处理导出
     *
     * @param taskId 任务id
     */
    void processDownloadTask(String taskId);
}

package com.xiaojusurvey.engine.core.survey.vo;

import lombok.Data;

import java.util.Map;

/**
 * @Description: 单个下载任务返回对象
 */
@Data
public class DownloadTaskVO {

    // 任务id
    private String taskId;

    // 问卷id
    private String surveyId;

    // 问卷短链
    private String surveyPath;

    // 文件链接
    private String url;

    // 文件key
    private String fileKey;

    // 文件名
    private String filename;

    // 文件大小
    private String fileSize;

    // 任务状态
    private String status;

    // 任务创建人ID
    private String creatorId;

    // 任务创建人
    private String creator;

    // 任务参数
    private Map<String, Object> params;

    // 任务生成时间
    private String createdAt;
}

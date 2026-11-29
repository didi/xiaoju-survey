package com.xiaojusurvey.engine.core.survey.vo;

import lombok.Data;

/**
 * @Description: 下载任务列表项返回对象
 */
@Data
public class DownloadTaskItemVO {

    // 任务id
    private String taskId;

    // 任务状态
    private String status;

    // 文件名
    private String filename;

    // 文件链接
    private String url;

    // 文件大小（可读格式）
    private String fileSize;

    // 任务生成时间
    private String createdAt;
}

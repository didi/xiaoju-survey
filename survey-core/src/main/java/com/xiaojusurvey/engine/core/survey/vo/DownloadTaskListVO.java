package com.xiaojusurvey.engine.core.survey.vo;

import lombok.Data;

import java.util.List;

/**
 * @Description: 下载任务列表返回对象
 */
@Data
public class DownloadTaskListVO {

    // 任务总数
    private Long total;

    // 任务列表
    private List<DownloadTaskItemVO> list;
}

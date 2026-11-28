package com.xiaojusurvey.engine.core.survey.param;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * @Description: 下载任务操作（查询/删除）参数对象
 */
@Data
public class DownloadTaskIdParam {

    @NotBlank(message = "任务ID不能为空")
    private String taskId;
}

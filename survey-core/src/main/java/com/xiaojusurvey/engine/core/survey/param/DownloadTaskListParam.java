package com.xiaojusurvey.engine.core.survey.param;

import lombok.Data;

import javax.validation.constraints.Min;

/**
 * @Description: 下载任务列表查询参数对象
 */
@Data
public class DownloadTaskListParam {

    // 页码，默认1
    @Min(value = 1, message = "页码必须大于0")
    private Integer pageIndex = 1;

    // 一页大小，默认20
    @Min(value = 1, message = "页大小必须大于0")
    private Integer pageSize = 20;
}

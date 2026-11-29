package com.xiaojusurvey.engine.core.survey.param;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * @Description: 创建下载任务参数对象
 */
@Data
public class CreateDownloadTaskParam {

    @NotBlank(message = "问卷ID不能为空")
    private String surveyId;

    // 是否脱敏，默认false
    private Boolean isMasked = false;
}

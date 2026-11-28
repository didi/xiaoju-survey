package com.xiaojusurvey.engine.common.enums;

import lombok.Getter;

/**
 * @Description: 下载任务状态枚举值
 */
@Getter
public enum DownloadTaskStatusEnum {

    //排队中
    WAITING("waiting"),

    //计算中
    COMPUTING("computing"),

    //导出成功
    SUCCEED("succeed"),

    //导出失败
    FAILED("failed");

    private final String status;

    DownloadTaskStatusEnum(String status) {
        this.status = status;
    }

}

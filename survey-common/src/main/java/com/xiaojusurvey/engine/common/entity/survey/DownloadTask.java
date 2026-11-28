package com.xiaojusurvey.engine.common.entity.survey;

import com.xiaojusurvey.engine.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Map;

/**
 * @Description: 下载任务表
 */
@Document("downloadTask")
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Data
public class DownloadTask extends BaseEntity {

    /**
     * 问卷ID
     */
    private String surveyId;

    /**
     * 问卷短链
     */
    private String surveyPath;

    /**
     * 文件链接
     */
    private String url;

    /**
     * 文件key
     */
    private String fileKey;

    /**
     * 任务创建人ID
     */
    private String creatorId;

    /**
     * 任务创建人
     */
    private String creator;

    /**
     * 文件名
     */
    private String filename;

    /**
     * 文件大小
     */
    private String fileSize;

    /**
     * 任务参数
     */
    private Map<String, Object> params;

    /**
     * 是否删除
     */
    private Boolean isDeleted;

    /**
     * 删除时间
     */
    private Long deletedAt;

    /**
     * 删除操作人ID
     */
    private String operatorId;

    /**
     * 删除操作人
     */
    private String operator;

    /**
     * 任务状态
     */
    private String status;

}

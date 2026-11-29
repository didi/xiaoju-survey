package com.xiaojusurvey.engine.core.survey.impl;

import com.xiaojusurvey.engine.common.constants.RespErrorCode;
import com.xiaojusurvey.engine.common.entity.survey.DownloadTask;
import com.xiaojusurvey.engine.common.entity.survey.SurveyPublish;
import com.xiaojusurvey.engine.common.enums.DownloadTaskStatusEnum;
import com.xiaojusurvey.engine.common.exception.ServiceException;
import com.xiaojusurvey.engine.core.survey.DataStatisticService;
import com.xiaojusurvey.engine.core.survey.DownloadTaskService;
import com.xiaojusurvey.engine.core.survey.SurveyPublishService;
import com.xiaojusurvey.engine.core.survey.param.CreateDownloadTaskParam;
import com.xiaojusurvey.engine.core.survey.param.DataTableParam;
import com.xiaojusurvey.engine.core.survey.param.DownloadTaskListParam;
import com.xiaojusurvey.engine.core.survey.vo.DataTableVO;
import com.xiaojusurvey.engine.core.survey.vo.DownloadTaskItemVO;
import com.xiaojusurvey.engine.core.survey.vo.DownloadTaskListVO;
import com.xiaojusurvey.engine.core.survey.vo.DownloadTaskVO;
import com.xiaojusurvey.engine.core.util.ByteArrayMultipartFile;
import com.xiaojusurvey.engine.extensions.file.model.FileReq;
import com.xiaojusurvey.engine.extensions.file.model.FileResp;
import com.xiaojusurvey.engine.extensions.file.service.FileService;
import com.xiaojusurvey.engine.repository.MongoRepository;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import javax.annotation.Resource;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * @Description: 下载任务ServiceImpl
 */
@Service
@Slf4j
public class DownloadTaskServiceImpl implements DownloadTaskService {

    /**
     * 导出分页大小
     */
    private static final int EXPORT_PAGE_SIZE = 200;

    private static final DateTimeFormatter FILE_NAME_TIME_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private static final DateTimeFormatter DISPLAY_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String[] FILE_SIZE_UNITS = {"Bytes", "KB", "MB", "GB", "TB"};

    private static final double FILE_SIZE_UNIT_BASE = 1024D;

    private static final String PATH_SEPARATOR_REGEX = "\\.";

    /**
     * 待执行任务队列，串行消费
     */
    private static final BlockingQueue<String> TASK_QUEUE = new LinkedBlockingQueue<>();

    /**
     * 是否已有消费线程在运行
     */
    private static final AtomicBoolean IS_EXECUTING = new AtomicBoolean(false);

    /**
     * 单线程执行器，保证任务串行执行
     */
    private final ExecutorService taskExecutor = new ThreadPoolExecutor(
            1,
            1,
            0L,
            TimeUnit.MILLISECONDS,
            new LinkedBlockingQueue<>(),
            runnable -> {
                Thread thread = new Thread(runnable, "download-task-executor");
                thread.setDaemon(true);
                return thread;
            });

    @Resource
    private MongoRepository mongoRepository;

    @Resource
    private SurveyPublishService surveyPublishService;

    @Resource
    private DataStatisticService dataStatisticService;

    @Resource
    private FileService fileService;

    @Override
    public String createDownloadTask(CreateDownloadTaskParam param, String creatorId, String creator) {
        SurveyPublish surveyPublish = surveyPublishService.getByPageId(param.getSurveyId());
        if (surveyPublish == null) {
            throw new ServiceException(RespErrorCode.SURVEY_NOT_FOUND.getMessage(), RespErrorCode.SURVEY_NOT_FOUND.getCode());
        }
        boolean isMasked = Boolean.TRUE.equals(param.getIsMasked());
        String filename = String.format("%s-%s回收数据-%s.xlsx", surveyPublish.getTitle(),
                isMasked ? "脱敏" : "原", FILE_NAME_TIME_FMT.format(Instant.now().atZone(ZoneId.systemDefault())));

        DownloadTask downloadTask = new DownloadTask();
        downloadTask.setSurveyId(param.getSurveyId());
        downloadTask.setSurveyPath(surveyPublish.getSurveyPath());
        downloadTask.setFileSize("计算中");
        downloadTask.setCreatorId(creatorId);
        downloadTask.setCreator(creator);
        Map<String, Object> params = new HashMap<>(2);
        params.put("isMasked", isMasked);
        params.put("title", surveyPublish.getTitle());
        downloadTask.setParams(params);
        downloadTask.setFilename(filename);
        downloadTask.setStatus(DownloadTaskStatusEnum.WAITING.getStatus());

        DownloadTask saved = mongoRepository.save(downloadTask);
        return saved.getId();
    }

    @Override
    public DownloadTaskListVO getDownloadTaskList(String creatorId, DownloadTaskListParam param) {
        Query query = new Query();
        query.addCriteria(Criteria.where("creatorId").is(creatorId));
        query.addCriteria(Criteria.where("isDeleted").ne(true));
        query.with(Sort.by(Sort.Direction.DESC, "createDate"));

        Long total = mongoRepository.count(query, DownloadTask.class);
        List<DownloadTask> taskList = mongoRepository.page(query, param.getPageIndex() - 1, param.getPageSize(),
                DownloadTask.class);

        DownloadTaskListVO result = new DownloadTaskListVO();
        result.setTotal(total);
        List<DownloadTaskItemVO> itemList = new ArrayList<>();
        if (!CollectionUtils.isEmpty(taskList)) {
            for (DownloadTask task : taskList) {
                itemList.add(convertToItemVO(task));
            }
        }
        result.setList(itemList);
        return result;
    }

    @Override
    public DownloadTaskVO getDownloadTaskById(String taskId) {
        DownloadTask task = findTaskById(taskId);
        if (task == null || Boolean.TRUE.equals(task.getIsDeleted())) {
            return null;
        }
        return convertToVO(task);
    }

    @Override
    public boolean deleteDownloadTask(String taskId, String operator, String operatorId) {
        Query query = new Query(Criteria.where("_id").is(taskId).and("isDeleted").ne(true));
        Update update = new Update();
        update.set("isDeleted", true);
        update.set("operator", operator);
        update.set("operatorId", operatorId);
        update.set("deletedAt", System.currentTimeMillis());
        DownloadTask updated = mongoRepository.findAndModify(query, update, DownloadTask.class);
        return updated != null;
    }

    @Override
    public void processDownloadTask(String taskId) {
        TASK_QUEUE.offer(taskId);
        if (IS_EXECUTING.compareAndSet(false, true)) {
            taskExecutor.submit(this::executeTask);
        }
    }

    /**
     * 串行消费任务队列
     */
    private void executeTask() {
        try {
            String taskId;
            while ((taskId = TASK_QUEUE.poll()) != null) {
                log.info("handle taskId: {}", taskId);
                DownloadTask taskInfo = findTaskById(taskId);
                if (taskInfo == null || Boolean.TRUE.equals(taskInfo.getIsDeleted())) {
                    // 不存在或者已删除的，不处理
                    continue;
                }
                handleDownloadTask(taskInfo);
            }
        } finally {
            IS_EXECUTING.set(false);
        }
        // 消费结束后若又有新任务入队，重新触发消费
        if (!TASK_QUEUE.isEmpty() && IS_EXECUTING.compareAndSet(false, true)) {
            taskExecutor.submit(this::executeTask);
        }
    }

    /**
     * 处理单个导出任务
     */
    private void handleDownloadTask(DownloadTask taskInfo) {
        try {
            // 更新任务状态为计算中
            updateTaskStatus(taskInfo.getId(), DownloadTaskStatusEnum.COMPUTING);

            // 开始计算任务
            List<String> xlsxHead = new ArrayList<>();
            List<List<Object>> xlsxBody = new ArrayList<>();
            collectExportData(taskInfo.getSurveyId(), readIsMasked(taskInfo), xlsxHead, xlsxBody);

            byte[] buffer = buildXlsx(xlsxHead, xlsxBody);

            // 上传文件
            FileReq fileReq = FileReq.builder()
                    .file(new ByteArrayMultipartFile("file", taskInfo.getFilename(), "application/octet-stream", buffer))
                    .build();
            FileResp fileResp = fileService.upload(fileReq);

            // 更新计算结果
            Query query = new Query(Criteria.where("_id").is(taskInfo.getId()));
            Update update = new Update();
            update.set("status", DownloadTaskStatusEnum.SUCCEED.getStatus());
            update.set("url", fileResp.getUrl());
            update.set("fileKey", fileResp.getKey());
            update.set("fileSize", String.valueOf(buffer.length));
            update.set("updateDate", System.currentTimeMillis());
            mongoRepository.updateFirst(query, update, DownloadTask.class);
        } catch (Exception e) {
            updateTaskStatus(taskInfo.getId(), DownloadTaskStatusEnum.FAILED);
            log.error("导出文件失败 taskId: {}, surveyId: {}, message: {}", taskInfo.getId(), taskInfo.getSurveyId(),
                    e.getMessage(), e);
        }
    }

    /**
     * 分页拉取并组装导出表头和表体数据
     */
    private void collectExportData(String surveyId, boolean isMasked,
                                   List<String> xlsxHead, List<List<Object>> xlsxBody) {
        DataTableParam dataTableParam = new DataTableParam();
        dataTableParam.setSurveyId(surveyId);
        dataTableParam.setIsMasked(isMasked);
        dataTableParam.setPageSize(EXPORT_PAGE_SIZE);

        int pageIndex = 1;
        int pageTotal = 1;
        while (pageIndex <= pageTotal) {
            dataTableParam.setPage(pageIndex);
            DataTableVO dataTable = dataStatisticService.getDataTable(dataTableParam);
            if (pageIndex == 1) {
                long total = dataTable.getTotal() == null ? 0 : dataTable.getTotal();
                pageTotal = (int) Math.ceil((double) total / EXPORT_PAGE_SIZE);
                if (!CollectionUtils.isEmpty(dataTable.getListHead())) {
                    for (DataTableVO.ListHeadItem headItem : dataTable.getListHead()) {
                        xlsxHead.add(stripHtml(headItem.getTitle()));
                    }
                }
            }
            if (!CollectionUtils.isEmpty(dataTable.getListBody()) && !CollectionUtils.isEmpty(dataTable.getListHead())) {
                for (Map<String, Object> bodyItem : dataTable.getListBody()) {
                    List<Object> bodyData = new ArrayList<>();
                    for (DataTableVO.ListHeadItem headItem : dataTable.getListHead()) {
                        Object val = getByPath(bodyItem, headItem.getField());
                        bodyData.add(val instanceof String ? stripHtml((String) val) : val);
                    }
                    xlsxBody.add(bodyData);
                }
            }
            pageIndex++;
        }
    }

    private DownloadTask findTaskById(String taskId) {
        return mongoRepository.findById(taskId, DownloadTask.class);
    }

    private void updateTaskStatus(String taskId, DownloadTaskStatusEnum status) {
        Query query = new Query(Criteria.where("_id").is(taskId));
        Update update = new Update();
        update.set("status", status.getStatus());
        update.set("updateDate", System.currentTimeMillis());
        mongoRepository.updateFirst(query, update, DownloadTask.class);
    }

    private boolean readIsMasked(DownloadTask taskInfo) {
        if (taskInfo.getParams() == null) {
            return false;
        }
        Object isMasked = taskInfo.getParams().get("isMasked");
        return Boolean.TRUE.equals(isMasked);
    }

    private DownloadTaskItemVO convertToItemVO(DownloadTask task) {
        DownloadTaskItemVO item = new DownloadTaskItemVO();
        item.setTaskId(task.getId());
        item.setStatus(task.getStatus());
        item.setFilename(task.getFilename());
        item.setUrl(task.getUrl());
        item.setFileSize(formatFileSize(task.getFileSize()));
        item.setCreatedAt(formatTime(task.getCreateDate()));
        return item;
    }

    private DownloadTaskVO convertToVO(DownloadTask task) {
        DownloadTaskVO vo = new DownloadTaskVO();
        vo.setTaskId(task.getId());
        vo.setSurveyId(task.getSurveyId());
        vo.setSurveyPath(task.getSurveyPath());
        vo.setUrl(task.getUrl());
        vo.setFileKey(task.getFileKey());
        vo.setFilename(task.getFilename());
        vo.setFileSize(task.getFileSize());
        vo.setStatus(task.getStatus());
        vo.setCreatorId(task.getCreatorId());
        vo.setCreator(task.getCreator());
        vo.setParams(task.getParams());
        vo.setCreatedAt(formatTime(task.getCreateDate()));
        return vo;
    }

    /**
     * 将字节数格式化为可读的文件大小
     */
    private String formatFileSize(String fileSize) {
        if (fileSize == null) {
            return null;
        }
        double size;
        try {
            size = Double.parseDouble(fileSize);
        } catch (NumberFormatException e) {
            return fileSize;
        }
        int unitIndex = 0;
        while (size >= FILE_SIZE_UNIT_BASE && unitIndex < FILE_SIZE_UNITS.length - 1) {
            size /= FILE_SIZE_UNIT_BASE;
            unitIndex++;
        }
        return Math.round(size) + " " + FILE_SIZE_UNITS[unitIndex];
    }

    private String formatTime(Long epochMilli) {
        if (epochMilli == null) {
            return null;
        }
        return DISPLAY_TIME_FMT.format(Instant.ofEpochMilli(epochMilli).atZone(ZoneId.systemDefault()));
    }

    /**
     * 去除字符串中的html标签，等价于Node端cheerio的text()
     */
    private String stripHtml(String html) {
        if (html == null) {
            return "";
        }
        return html.replaceAll("<[^>]*>", "");
    }

    /**
     * 按点分路径从Map中取值，等价于Node端lodash的get
     */
    private Object getByPath(Map<String, Object> data, String path) {
        if (data == null || path == null || path.isEmpty()) {
            return "";
        }
        Object current = data;
        for (String key : path.split(PATH_SEPARATOR_REGEX)) {
            if (!(current instanceof Map)) {
                current = "";
                break;
            }
            current = ((Map<?, ?>) current).get(key);
            if (current == null) {
                current = "";
                break;
            }
        }
        return current;
    }

    /**
     * 使用POI构建xlsx字节流
     */
    private byte[] buildXlsx(List<String> head, List<List<Object>> body) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("sheet1");
            Row headRow = sheet.createRow(0);
            for (int i = 0; i < head.size(); i++) {
                headRow.createCell(i).setCellValue(head.get(i));
            }
            for (int r = 0; r < body.size(); r++) {
                Row row = sheet.createRow(r + 1);
                List<Object> rowData = body.get(r);
                for (int c = 0; c < rowData.size(); c++) {
                    Object val = rowData.get(c);
                    if (val instanceof Number) {
                        row.createCell(c).setCellValue(((Number) val).doubleValue());
                    } else {
                        row.createCell(c).setCellValue(val == null ? "" : String.valueOf(val));
                    }
                }
            }
            workbook.write(out);
            return out.toByteArray();
        }
    }
}

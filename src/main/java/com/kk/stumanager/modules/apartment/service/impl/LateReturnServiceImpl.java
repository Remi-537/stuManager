package com.kk.stumanager.modules.apartment.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.apartment.dto.LateReturnAttachmentInput;
import com.kk.stumanager.modules.apartment.dto.LateReturnQuery;
import com.kk.stumanager.modules.apartment.dto.LateReturnSubmit;
import com.kk.stumanager.modules.apartment.entity.AptLateReturn;
import com.kk.stumanager.modules.apartment.mapper.AptLateReturnMapper;
import com.kk.stumanager.modules.apartment.service.LateReturnService;
import com.kk.stumanager.modules.apartment.vo.LateReturnAttachmentVO;
import com.kk.stumanager.modules.apartment.vo.LateReturnClassVO;
import com.kk.stumanager.modules.apartment.vo.LateReturnRecordVO;
import com.kk.stumanager.modules.apartment.vo.LateReturnStudentVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 晚归登记业务实现。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LateReturnServiceImpl implements LateReturnService {

    private static final int MAX_ATTACHMENTS = 6;
    private static final int MAX_FILE_NAME_LENGTH = 200;
    private static final int MAX_FILE_URL_LENGTH = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 100;

    private final AptLateReturnMapper lateReturnMapper;
    private final ObjectMapper objectMapper;

    @Override
    public List<LateReturnClassVO> classOptions() {
        return lateReturnMapper.findClassOptions();
    }

    @Override
    public LateReturnStudentVO findStudentByClassAndNameAndNo(Long classId, String name, String studentNo) {
        if (classId == null || classId < 1) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择班级");
        }
        String normalizedName = name == null ? "" : name.trim();
        if (normalizedName.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请输入姓名");
        }
        String normalizedNo = studentNo == null ? "" : studentNo.trim();
        if (normalizedNo.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请输入学号");
        }
        LateReturnStudentVO student = lateReturnMapper.findStudentByClassAndNameAndNo(classId, normalizedName, normalizedNo);
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "未找到匹配的在读学生，请核对班级、姓名和学号");
        }
        return student;
    }

    @Override
    public LateReturnStudentVO findStudentByNo(String studentNo) {
        String normalized = studentNo == null ? "" : studentNo.trim();
        if (normalized.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "学号不能为空");
        }
        LateReturnStudentVO student = lateReturnMapper.findStudentByNo(normalized);
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "未找到该学号对应的在读学生，请核对后重试");
        }
        return student;
    }

    @Override
    public Long submit(LateReturnSubmit dto, String clientIp) {
        LateReturnStudentVO student = findStudentByNo(dto.getStudentNo());
        AptLateReturn record = new AptLateReturn();
        record.setStudentId(student.getStudentId());
        record.setStudentNo(student.getStudentNo());
        record.setStudentName(student.getName());
        record.setCollegeName(student.getCollegeName());
        record.setClassName(student.getClassName());
        record.setBuildingName(student.getBuildingName());
        record.setRoomNo(student.getRoomNo());
        record.setBedNo(student.getBedNo());
        record.setDormText(student.getDormText() == null || student.getDormText().isBlank()
                ? "未分配宿舍" : student.getDormText());
        record.setLateTime(dto.getLateTime() == null ? LocalDateTime.now() : dto.getLateTime());
        record.setReason(dto.getReason().trim());
        record.setAttachmentJson(attachmentsToJson(dto.getAttachments()));
        record.setSubmitIp(clientIp);
        lateReturnMapper.insertLateReturn(record);
        return record.getId();
    }

    @Override
    public PageResult<LateReturnRecordVO> page(LateReturnQuery query) {
        if (query.getDateFrom() != null && query.getDateTo() != null
                && query.getDateFrom().isAfter(query.getDateTo())) {
            throw new BusinessException("开始日期不能晚于结束日期");
        }
        int pageNum = query.getPageNum() == null || query.getPageNum() < 1 ? 1 : query.getPageNum();
        int pageSize = query.getPageSize() == null || query.getPageSize() < 1
                ? DEFAULT_PAGE_SIZE : Math.min(query.getPageSize(), MAX_PAGE_SIZE);
        String keyword = query.getKeyword() == null || query.getKeyword().isBlank()
                ? null : query.getKeyword().trim();
        LocalDateTime dateFrom = query.getDateFrom() == null ? null : query.getDateFrom().atStartOfDay();
        LocalDateTime dateToExclusive = query.getDateTo() == null ? null : query.getDateTo().plusDays(1).atStartOfDay();

        long total = lateReturnMapper.countPage(keyword, dateFrom, dateToExclusive);
        List<LateReturnRecordVO> records = total == 0
                ? List.of()
                : lateReturnMapper.findPage(keyword, dateFrom, dateToExclusive, (long) (pageNum - 1) * pageSize, pageSize);
        fillAttachments(records);
        return new PageResult<>(total, records);
    }

    /** 分页后按 ID 批量补齐附件，避免逐行查询。 */
    private void fillAttachments(List<LateReturnRecordVO> records) {
        if (records == null || records.isEmpty()) return;
        List<Long> ids = records.stream().map(LateReturnRecordVO::getId).toList();
        Map<Long, String> jsonById = new HashMap<>();
        for (AptLateReturn row : lateReturnMapper.findAttachmentsByIds(ids)) {
            jsonById.put(row.getId(), row.getAttachmentJson());
        }
        records.forEach(vo -> vo.setAttachments(parseAttachments(jsonById.get(vo.getId()))));
    }

    /** 附件入参 → 入库 JSON；只接受上传接口产出的地址，并按 URL 去重。 */
    private String attachmentsToJson(List<LateReturnAttachmentInput> inputs) {
        if (inputs == null || inputs.isEmpty()) return null;
        if (inputs.size() > MAX_ATTACHMENTS) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "附件最多 " + MAX_ATTACHMENTS + " 个");
        }
        List<LateReturnAttachmentVO> items = new ArrayList<>();
        Set<String> seenUrls = new HashSet<>();
        for (LateReturnAttachmentInput input : inputs) {
            if (input == null) continue;
            String url = input.getUrl() == null ? "" : input.getUrl().trim();
            if (!isAllowedFileUrl(url)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "附件地址不合法，请重新上传");
            }
            if (!seenUrls.add(url)) continue;
            LateReturnAttachmentVO item = new LateReturnAttachmentVO();
            item.setName(sanitizeFileName(input.getName(), url));
            item.setUrl(url);
            item.setSize(input.getSize() == null || input.getSize() < 0 ? 0L : input.getSize());
            items.add(item);
        }
        if (items.isEmpty()) return null;
        try {
            return objectMapper.writeValueAsString(items);
        } catch (Exception e) {
            log.warn("晚归登记附件序列化失败", e);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "附件信息保存失败，请重试");
        }
    }

    /** 入库 JSON → VO；脏数据不让整页 500，降级为空列表。 */
    private List<LateReturnAttachmentVO> parseAttachments(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return Arrays.asList(objectMapper.readValue(json, LateReturnAttachmentVO[].class));
        } catch (Exception e) {
            log.warn("晚归登记附件解析失败: {}", e.getMessage());
            return List.of();
        }
    }

    /** 只接受上传接口产出的地址：本地 /file/view/... 或 http(s) 绝对地址。 */
    private boolean isAllowedFileUrl(String url) {
        if (url.isEmpty() || url.length() > MAX_FILE_URL_LENGTH
                || url.chars().anyMatch(Character::isWhitespace)) {
            return false;
        }
        if (url.startsWith("https://") || url.startsWith("http://")) {
            return true;
        }
        return url.startsWith("/") && url.contains("/file/view/") && !url.contains("..");
    }

    /** 文件名只用于展示与下载名：去掉目录部分、控制字符与 Windows 非法字符。 */
    private String sanitizeFileName(String raw, String url) {
        String name = raw == null ? "" : raw.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1)
                .replaceAll("[\\u0000-\\u001F\\u007F:*?\"<>|]", "")
                .trim();
        if (name.isEmpty()) {
            name = url.substring(url.lastIndexOf('/') + 1);
        }
        return name.length() > MAX_FILE_NAME_LENGTH ? name.substring(name.length() - MAX_FILE_NAME_LENGTH) : name;
    }
}

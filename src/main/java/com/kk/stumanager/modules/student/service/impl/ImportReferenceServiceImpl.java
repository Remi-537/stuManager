package com.kk.stumanager.modules.student.service.impl;

import com.kk.stumanager.common.excel.ImportReferenceRow;
import com.kk.stumanager.modules.student.dto.EduCollegeQuery;
import com.kk.stumanager.modules.student.dto.EduMajorQuery;
import com.kk.stumanager.modules.student.entity.EduCollege;
import com.kk.stumanager.modules.student.mapper.EduClassMapper;
import com.kk.stumanager.modules.student.mapper.EduCollegeMapper;
import com.kk.stumanager.modules.student.mapper.EduMajorMapper;
import com.kk.stumanager.modules.student.service.ImportReferenceService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.student.vo.EduMajorVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 导入模板的编码参照数据。 */
@Service
public class ImportReferenceServiceImpl implements ImportReferenceService {

    private final EduCollegeMapper eduCollegeMapper;
    private final EduMajorMapper eduMajorMapper;
    private final EduClassMapper eduClassMapper;

    public ImportReferenceServiceImpl(EduCollegeMapper eduCollegeMapper,
                                      EduMajorMapper eduMajorMapper,
                                      EduClassMapper eduClassMapper) {
        this.eduCollegeMapper = eduCollegeMapper;
        this.eduMajorMapper = eduMajorMapper;
        this.eduClassMapper = eduClassMapper;
    }

    @Override
    public List<ImportReferenceRow> list() {
        List<EduCollege> colleges = activeColleges();
        List<EduMajorVO> majors = activeMajors();
        List<EduClassVO> classes = eduClassMapper.findAllOptions();

        Map<Long, String> collegeCodes = new HashMap<>();
        Map<Long, String> collegeNames = new HashMap<>();
        Map<Long, String> majorCodes = new HashMap<>();
        Map<Long, String> majorNames = new HashMap<>();

        List<ImportReferenceRow> rows = new ArrayList<>();
        for (EduCollege college : colleges) {
            collegeCodes.put(college.getId(), college.getCollegeCode());
            collegeNames.put(college.getId(), college.getCollegeName());
            rows.add(row("学院", college.getCollegeCode(), college.getCollegeName(),
                    null, null, null, null, null, statusText(college.getStatus())));
        }
        for (EduMajorVO major : majors) {
            majorCodes.put(major.getId(), major.getMajorCode());
            majorNames.put(major.getId(), major.getMajorName());
            rows.add(row("专业",
                    collegeCodes.get(major.getCollegeId()), major.getCollegeName(),
                    major.getMajorCode(), major.getMajorName(),
                    null, null, null, statusText(major.getStatus())));
        }
        for (EduClassVO clazz : classes) {
            rows.add(row("班级",
                    collegeCodes.get(clazz.getCollegeId()), clazz.getCollegeName(),
                    majorCodes.get(clazz.getMajorId()), clazz.getMajorName(),
                    clazz.getClassCode(), clazz.getClassName(), clazz.getGrade(),
                    statusText(clazz.getStatus())));
        }
        return rows;
    }

    private List<EduCollege> activeColleges() {
        EduCollegeQuery query = new EduCollegeQuery();
        query.setDeleted(0);
        return eduCollegeMapper.findByQuery(query);
    }

    private List<EduMajorVO> activeMajors() {
        EduMajorQuery query = new EduMajorQuery();
        query.setDeleted(0);
        return eduMajorMapper.findByQuery(query);
    }

    private static ImportReferenceRow row(String level,
                                          String collegeCode,
                                          String collegeName,
                                          String majorCode,
                                          String majorName,
                                          String classCode,
                                          String className,
                                          String grade,
                                          String statusText) {
        ImportReferenceRow row = new ImportReferenceRow();
        row.setLevel(level);
        row.setCollegeCode(collegeCode);
        row.setCollegeName(collegeName);
        row.setMajorCode(majorCode);
        row.setMajorName(majorName);
        row.setClassCode(classCode);
        row.setClassName(className);
        row.setGrade(grade);
        row.setStatusText(statusText);
        return row;
    }

    private static String statusText(Integer status) {
        if (status == null) return "—";
        return status == 1 ? "停用" : "正常";
    }
}

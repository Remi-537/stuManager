package com.kk.stumanager.modules.apartment.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.apartment.dto.ApartmentBedAssign;
import com.kk.stumanager.modules.apartment.dto.ApartmentBedImport;
import com.kk.stumanager.modules.apartment.dto.ApartmentBuildingSave;
import com.kk.stumanager.modules.apartment.dto.ApartmentImportResult;
import com.kk.stumanager.modules.apartment.dto.ApartmentRelocate;
import com.kk.stumanager.modules.apartment.dto.ApartmentRoomSave;
import com.kk.stumanager.modules.apartment.service.ApartmentService;
import com.kk.stumanager.modules.apartment.vo.ApartmentBedExport;
import com.kk.stumanager.modules.apartment.vo.ApartmentBedOptionVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentOverviewVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentStudentDetailVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentStudentOptionVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** 公寓管理。 */
@Slf4j
@RestController
@RequestMapping("/apartment")
@RequiredArgsConstructor
public class ApartmentController {

    private final ApartmentService apartmentService;

    /** 查询楼栋、楼层、房间、床位与入住学生的聚合视图。 */
    @SaCheckPermission("apartment:list")
    @GetMapping("/overview")
    public Result<ApartmentOverviewVO> overview(
            @RequestParam(required = false) Long buildingId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer floorNo,
            @RequestParam(required = false, defaultValue = "all") String occupancy,
            HttpServletRequest request) {
        log.info("用户[{}]请求[公寓概览 buildingId={} floorNo={} occupancy={}], IP={}",
                StpUtil.getLoginIdAsString(), buildingId, floorNo, occupancy, IPUtils.getClientIp(request));
        return Result.success(apartmentService.overview(buildingId, keyword, floorNo, occupancy));
    }

    /** 查询尚未分配床位的在读学生，最多返回 30 条。 */
    @SaCheckPermission("apartment:assign")
    @GetMapping("/student-options")
    public Result<List<ApartmentStudentOptionVO>> studentOptions(
            @RequestParam(required = false) String keyword) {
        return Result.success(apartmentService.studentOptions(keyword));
    }

    /** 点击入住学生时查看基本信息与当前住宿信息。 */
    @SaCheckPermission("apartment:list")
    @GetMapping("/student/{studentId}")
    public Result<ApartmentStudentDetailVO> studentDetail(@PathVariable Long studentId) {
        return Result.success(apartmentService.studentDetail(studentId));
    }

    /** 查询可更换的目标床位；已入住床位表示将与该学生互换。 */
    @SaCheckPermission("apartment:assign")
    @GetMapping("/student/{studentId}/bed-options")
    public Result<List<ApartmentBedOptionVO>> bedOptions(
            @PathVariable Long studentId, @RequestParam(required = false) String keyword) {
        return Result.success(apartmentService.bedOptions(studentId, keyword));
    }

    @SaCheckPermission("apartment:assign")
    @OperationLog(module = "公寓管理", action = "更换寝室")
    @PostMapping("/student/{studentId}/relocate")
    public Result<Void> relocate(@PathVariable Long studentId, @RequestBody @Valid ApartmentRelocate dto) {
        apartmentService.relocate(studentId, dto);
        return Result.success();
    }

    /** 按用户提供的十四列表格模板批量安排入住；缺少楼栋或房间时自动创建。 */
    @SaCheckPermission("apartment:manage")
    @OperationLog(module = "公寓管理", action = "导入床位安排")
    @PostMapping("/import")
    public Result<ApartmentImportResult> importExcel(@RequestParam("file") MultipartFile file) throws IOException {
        return Result.success(apartmentService.importExcel(file.getInputStream()));
    }

    /** 下载与用户提供文件相同列顺序的导入模板。 */
    @SaCheckPermission("apartment:list")
    @GetMapping("/import-template")
    public void importTemplate(HttpServletResponse response) throws IOException {
        ApartmentBedImport sample = new ApartmentBedImport();
        sample.setStudentNo("20230001");
        sample.setStudentName("张三");
        sample.setExpectedCheckIn("2026-09-01");
        sample.setAddress("北苑校区-C3B-2-205-2号床");
        sample.setCampus("北苑校区");
        sample.setBuilding("C3B");
        sample.setFloor("2");
        sample.setRoom("205");
        sample.setBed("2号床");
        writeExcel(response, "床位安排入住模板.xlsx", ApartmentBedImport.class, List.of(sample));
    }

    /** 导出当前床位安排，列顺序与导入模板一致；buildingId 可空表示全部楼栋。 */
    @SaCheckPermission("apartment:list")
    @OperationLog(module = "公寓管理", action = "导出床位安排")
    @GetMapping("/export")
    public void export(@RequestParam(required = false) Long buildingId,
                       HttpServletResponse response) throws IOException {
        List<ApartmentBedExport> rows = apartmentService.buildExportRows(buildingId);
        writeExcel(response, "床位安排.xlsx", ApartmentBedExport.class, rows);
    }

    @SaCheckPermission("apartment:manage")
    @OperationLog(module = "公寓管理", action = "新增楼栋")
    @PostMapping("/building")
    public Result<Long> createBuilding(@RequestBody @Valid ApartmentBuildingSave dto) {
        return Result.success(apartmentService.createBuilding(dto));
    }

    @SaCheckPermission("apartment:manage")
    @OperationLog(module = "公寓管理", action = "编辑楼栋")
    @PutMapping("/building/{id}")
    public Result<Void> updateBuilding(@PathVariable Long id, @RequestBody @Valid ApartmentBuildingSave dto) {
        apartmentService.updateBuilding(id, dto);
        return Result.success();
    }

    @SaCheckPermission("apartment:manage")
    @OperationLog(module = "公寓管理", action = "删除楼栋")
    @DeleteMapping("/building/{id}")
    public Result<Void> deleteBuilding(@PathVariable Long id) {
        apartmentService.deleteBuilding(id);
        return Result.success();
    }

    @SaCheckPermission("apartment:manage")
    @OperationLog(module = "公寓管理", action = "新增房间")
    @PostMapping("/room")
    public Result<Long> createRoom(@RequestBody @Valid ApartmentRoomSave dto) {
        return Result.success(apartmentService.createRoom(dto));
    }

    @SaCheckPermission("apartment:manage")
    @OperationLog(module = "公寓管理", action = "编辑房间")
    @PutMapping("/room/{id}")
    public Result<Void> updateRoom(@PathVariable Long id, @RequestBody @Valid ApartmentRoomSave dto) {
        apartmentService.updateRoom(id, dto);
        return Result.success();
    }

    @SaCheckPermission("apartment:manage")
    @OperationLog(module = "公寓管理", action = "删除房间")
    @DeleteMapping("/room/{id}")
    public Result<Void> deleteRoom(@PathVariable Long id) {
        apartmentService.deleteRoom(id);
        return Result.success();
    }

    @SaCheckPermission("apartment:assign")
    @OperationLog(module = "公寓管理", action = "办理入住")
    @PostMapping("/bed/{bedId}/assign")
    public Result<Void> assign(@PathVariable Long bedId, @RequestBody @Valid ApartmentBedAssign dto) {
        apartmentService.assign(bedId, dto);
        return Result.success();
    }

    @SaCheckPermission("apartment:assign")
    @OperationLog(module = "公寓管理", action = "办理退宿")
    @DeleteMapping("/bed/{bedId}/assign")
    public Result<Void> unassign(@PathVariable Long bedId) {
        apartmentService.unassign(bedId);
        return Result.success();
    }

    private static void writeExcel(HttpServletResponse response, String fileName,
                                   Class<?> head, List<?> rows) throws IOException {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-Disposition", "attachment; filename*=utf-8''" + encoded);
        EasyExcel.write(response.getOutputStream(), head).sheet("SheetJS").doWrite(rows);
    }
}

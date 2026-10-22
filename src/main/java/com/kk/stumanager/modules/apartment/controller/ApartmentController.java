package com.kk.stumanager.modules.apartment.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.excel.ExcelTemplateUtils;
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
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.student.service.ImportReferenceService;
import com.kk.stumanager.modules.apartment.entity.ApartmentBuilding;
import com.kk.stumanager.modules.apartment.entity.ApartmentRoom;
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
    private final ImportReferenceService importReferenceService;

        // 权限：需 apartment:list，楼栋/房间数据范围由 Service 统一校验。
    /**
     * 查询公寓概览
     *
     * @param buildingId 楼栋 ID，可空
     * @param keyword 房间号或类型关键字，可空
     * @param floorNo 楼层，可空
     * @param occupancy 入住筛选：all、vacant、partial、full
     * @return 公寓概览及楼栋、楼层、房间和床位数据
     */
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

        // 权限：需 apartment:assign，学生与可入住范围由 Service 统一校验。
    /**
     * 查询可入住学生
     *
     * @param keyword 学号或姓名关键字，可空
     * @return 尚未分配床位的在读学生，最多 30 条
     */
    @SaCheckPermission("apartment:assign")
    @GetMapping("/student-options")
    public Result<List<ApartmentStudentOptionVO>> studentOptions(
            @RequestParam(required = false) String keyword) {
        return Result.success(apartmentService.studentOptions(keyword));
    }

        // 权限：需 apartment:list，学生住宿详情由 Service 校验数据范围。
    /**
     * 查询学生住宿详情
     *
     * @param studentId 学生档案 ID
     * @return 学生基本信息与当前住宿信息
     */
    @SaCheckPermission("apartment:list")
    @GetMapping("/student/{studentId}")
    public Result<ApartmentStudentDetailVO> studentDetail(@PathVariable Long studentId) {
        return Result.success(apartmentService.studentDetail(studentId));
    }

        // 权限：需 apartment:assign；目标床位与学生范围由 Service 再校验。
    /**
     * 查询可更换床位
     *
     * @param studentId 学生档案 ID
     * @param keyword 楼栋、房间或床号关键字，可空
     * @return 可用床位；已入住床位表示将与该学生互换
     */
    // 权限：需 apartment:assign，目标床位由 Service 校验。
    @SaCheckPermission("apartment:assign")
    @GetMapping("/student/{studentId}/bed-options")
    public Result<List<ApartmentBedOptionVO>> bedOptions(
            @PathVariable Long studentId, @RequestParam(required = false) String keyword) {
        return Result.success(apartmentService.bedOptions(studentId, keyword));
    }

    // 权限：需 apartment:assign，Service 校验学生和目标床位。
    @SaCheckPermission("apartment:assign")
    @OperationLog(module = "公寓管理", action = "更换寝室")
    @PostMapping("/student/{studentId}/relocate")
    public Result<Void> relocate(@PathVariable Long studentId, @RequestBody @Valid ApartmentRelocate dto) {
        apartmentService.relocate(studentId, dto);
        return Result.success();
    }

        // 权限：需 apartment:manage。
    /**
     * 批量导入床位安排
     *
     * @param file Excel 文件，必填
     * @return 导入成功、失败数量及逐行错误
     * @throws IOException 读取上传文件失败时抛出
     */
    @SaCheckPermission("apartment:manage")
    @OperationLog(module = "公寓管理", action = "导入床位安排")
    @PostMapping("/import")
    public Result<ApartmentImportResult> importExcel(@RequestParam("file") MultipartFile file) throws IOException {
        return Result.success(apartmentService.importExcel(file.getInputStream()));
    }

        // 权限：需 apartment:list。
    /**
     * 下载床位安排模板
     *
     * @param response HTTP 响应，用于写入 Excel 文件流
     * @return 无统一响应体，直接输出模板文件
     * @throws IOException 写入文件流失败时抛出
     */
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
        ExcelTemplateUtils.writeSingleSheet(response, "床位安排入住模板.xlsx", "床位安排",
                ApartmentBedImport.class, List.of(sample), importReferenceService.list());
    }

        // 权限：需 apartment:list，导出范围由 Service 校验。
    /**
     * 导出床位安排
     *
     * @param buildingId 楼栋 ID，可空表示全部楼栋
     * @param response HTTP 响应，用于写入 Excel 文件流
     * @return 无统一响应体，直接输出导出文件
     * @throws IOException 写入文件流失败时抛出
     */
    @SaCheckPermission("apartment:list")
    @OperationLog(module = "公寓管理", action = "导出床位安排")
    @GetMapping("/export")
    public void export(@RequestParam(required = false) Long buildingId,
                       HttpServletResponse response) throws IOException {
        List<ApartmentBedExport> rows = apartmentService.buildExportRows(buildingId);
        writeExcel(response, "床位安排.xlsx", ApartmentBedExport.class, rows);
    }

    // 权限：需 apartment:manage。
    @SaCheckPermission("apartment:manage")
    @OperationLog(module = "公寓管理", action = "新增楼栋")
    @PostMapping("/building")
    public Result<Long> createBuilding(@RequestBody @Valid ApartmentBuildingSave dto) {
        return Result.success(apartmentService.createBuilding(dto));
    }

    // 权限：需 apartment:manage。
    @SaCheckPermission("apartment:manage")
    @OperationLog(module = "公寓管理", action = "编辑楼栋")
    @PutMapping("/building/{id}")
    public Result<Void> updateBuilding(@PathVariable Long id, @RequestBody @Valid ApartmentBuildingSave dto) {
        apartmentService.updateBuilding(id, dto);
        return Result.success();
    }

    // 权限：需 apartment:manage。
    @SaCheckPermission("apartment:manage")
    @OperationLog(module = "公寓管理", action = "删除楼栋")
    @DeleteMapping("/building/{id}")
    public Result<Void> deleteBuilding(@PathVariable Long id) {
        apartmentService.deleteBuilding(id);
        return Result.success();
    }

        // 权限：admin 角色可查看公寓回收站。
    /**
     * 查询已删除楼栋
     *
     * @param pageNum 页码，可空默认 1
     * @param pageSize 每页条数，可空默认 10，最大 100
     * @return 已删除楼栋分页数据
     */
    @cn.dev33.satoken.annotation.SaCheckRole("admin")
    @GetMapping("/building/recycle/page")
    public Result<PageResult<ApartmentBuilding>> recycleBuildings(
            @RequestParam(required = false) Integer pageNum, @RequestParam(required = false) Integer pageSize) {
        return Result.success(apartmentService.recycleBuildings(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize));
    }

        // 权限：admin 角色可恢复公寓回收站记录。
    /**
     * 恢复已删除楼栋
     *
     * @param id 楼栋 ID
     * @return 恢复结果；编码冲突返回 400 并指出占用楼栋
     */
    @cn.dev33.satoken.annotation.SaCheckRole("admin")
    @PutMapping("/building/recycle/{id}/restore")
    public Result<Void> restoreBuilding(@PathVariable Long id) {
        apartmentService.restoreBuilding(id);
        return Result.success();
    }

    /**
     * 彻底删除已删除楼栋
     *
     * @param id 楼栋 ID
     * @return 删除结果；仍有房间记录时返回 400
     */
    // 权限：admin 角色可以永久删除回收站记录。
    @cn.dev33.satoken.annotation.SaCheckRole("admin")
    @DeleteMapping("/building/{id}/hard")
    public Result<Void> hardDeleteBuilding(@PathVariable Long id) {
        apartmentService.hardDeleteBuilding(id);
        return Result.success();
    }

    // 权限：需 apartment:manage。
    @SaCheckPermission("apartment:manage")
    @OperationLog(module = "公寓管理", action = "新增房间")
    @PostMapping("/room")
    public Result<Long> createRoom(@RequestBody @Valid ApartmentRoomSave dto) {
        return Result.success(apartmentService.createRoom(dto));
    }

    // 权限：需 apartment:manage。
    @SaCheckPermission("apartment:manage")
    @OperationLog(module = "公寓管理", action = "编辑房间")
    @PutMapping("/room/{id}")
    public Result<Void> updateRoom(@PathVariable Long id, @RequestBody @Valid ApartmentRoomSave dto) {
        apartmentService.updateRoom(id, dto);
        return Result.success();
    }

    // 权限：需 apartment:manage。
    @SaCheckPermission("apartment:manage")
    @OperationLog(module = "公寓管理", action = "删除房间")
    @DeleteMapping("/room/{id}")
    public Result<Void> deleteRoom(@PathVariable Long id) {
        apartmentService.deleteRoom(id);
        return Result.success();
    }

        // 权限：admin 角色可查看公寓回收站。
    /**
     * 查询已删除房间
     *
     * @param pageNum 页码，可空默认 1
     * @param pageSize 每页条数，可空默认 10，最大 100
     * @return 已删除房间分页数据
     */
    @cn.dev33.satoken.annotation.SaCheckRole("admin")
    @GetMapping("/room/recycle/page")
    public Result<PageResult<ApartmentRoom>> recycleRooms(
            @RequestParam(required = false) Integer pageNum, @RequestParam(required = false) Integer pageSize) {
        return Result.success(apartmentService.recycleRooms(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize));
    }

        // 权限：admin 角色可恢复公寓回收站记录。
    /**
     * 恢复已删除房间
     *
     * @param id 房间 ID
     * @return 恢复结果；同楼栋房号冲突返回 400
     */
    @cn.dev33.satoken.annotation.SaCheckRole("admin")
    @PutMapping("/room/recycle/{id}/restore")
    public Result<Void> restoreRoom(@PathVariable Long id) {
        apartmentService.restoreRoom(id);
        return Result.success();
    }

    /**
     * 彻底删除已删除房间
     *
     * @param id 房间 ID
     * @return 删除结果；仍有关联入住记录时返回 400
     */
    // 权限：admin 角色可以永久删除回收站记录。
    @cn.dev33.satoken.annotation.SaCheckRole("admin")
    @DeleteMapping("/room/{id}/hard")
    public Result<Void> hardDeleteRoom(@PathVariable Long id) {
        apartmentService.hardDeleteRoom(id);
        return Result.success();
    }

    // 权限：需 apartment:assign，目标床位和学生由 Service 校验。
    @SaCheckPermission("apartment:assign")
    @OperationLog(module = "公寓管理", action = "办理入住")
    @PostMapping("/bed/{bedId}/assign")
    public Result<Void> assign(@PathVariable Long bedId, @RequestBody @Valid ApartmentBedAssign dto) {
        apartmentService.assign(bedId, dto);
        return Result.success();
    }

    // 权限：需 apartment:assign，退宿对象由 Service 校验。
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

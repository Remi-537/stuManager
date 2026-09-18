package com.kk.stumanager.modules.apartment.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.apartment.dto.ApartmentBedAssign;
import com.kk.stumanager.modules.apartment.dto.ApartmentBuildingSave;
import com.kk.stumanager.modules.apartment.dto.ApartmentRoomSave;
import com.kk.stumanager.modules.apartment.service.ApartmentService;
import com.kk.stumanager.modules.apartment.vo.ApartmentOverviewVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentStudentOptionVO;
import jakarta.servlet.http.HttpServletRequest;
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
}

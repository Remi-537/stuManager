package com.kk.stumanager.modules.apartment.service.impl;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.utils.MaskUtils;
import com.kk.stumanager.modules.apartment.dto.ApartmentBedAssign;
import com.kk.stumanager.modules.apartment.dto.ApartmentBedRow;
import com.kk.stumanager.modules.apartment.dto.ApartmentBuildingSave;
import com.kk.stumanager.modules.apartment.dto.ApartmentImportResult;
import com.kk.stumanager.modules.apartment.dto.ApartmentRelocate;
import com.kk.stumanager.modules.apartment.dto.ApartmentRoomSave;
import com.kk.stumanager.modules.apartment.entity.ApartmentBuilding;
import com.kk.stumanager.modules.apartment.entity.ApartmentRoom;
import com.kk.stumanager.modules.apartment.mapper.ApartmentMapper;
import com.kk.stumanager.modules.apartment.service.ApartmentService;
import com.kk.stumanager.modules.apartment.vo.ApartmentBedDetailVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentBedOptionVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentBedVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentBuildingVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentFloorVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentOverviewVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentRoomVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentStudentOptionVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentStudentDetailVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 公寓管理业务实现。 */
@Service
@RequiredArgsConstructor
public class ApartmentServiceImpl implements ApartmentService {

    private static final List<String> OCCUPANCY_VALUES = List.of("all", "vacant", "partial", "full");
    /** 房间号数字前缀 → 楼层（302 → 3 层、1201 → 12 层），与 lesson52 历史迁移同口径。 */
    private static final Pattern ROOM_FLOOR_PREFIX = Pattern.compile("^(\\d+)");

    private final ApartmentMapper apartmentMapper;

    /** 导入逐行事务必须经 Spring 代理调用，避免一行失败回滚整批。 */
    @Lazy
    @Autowired
    private ApartmentService apartmentService;

    @Override
    public ApartmentOverviewVO overview(Long buildingId, String keyword, Integer floorNo, String occupancy) {
        String normalizedOccupancy = blankToNull(occupancy);
        if (normalizedOccupancy == null) normalizedOccupancy = "all";
        normalizedOccupancy = normalizedOccupancy.toLowerCase();
        if (!OCCUPANCY_VALUES.contains(normalizedOccupancy)) {
            throw new BusinessException("入住状态筛选值非法");
        }

        List<ApartmentBuildingVO> buildings = apartmentMapper.findBuildings();
        buildings.forEach(this::fillBuildingText);
        ApartmentBuildingVO selected = buildings.stream()
                .filter(item -> item.getId().equals(buildingId))
                .findFirst()
                .orElse(buildings.isEmpty() ? null : buildings.get(0));

        ApartmentOverviewVO result = new ApartmentOverviewVO();
        result.setBuildings(buildings);
        result.setSelectedBuilding(selected);
        result.setTotalBuildingCount(apartmentMapper.countAllBuildings());
        result.setTotalRoomCount(apartmentMapper.countAllRooms());
        result.setTotalBedCount(apartmentMapper.countAllBeds());
        result.setTotalOccupiedCount(apartmentMapper.countAllOccupiedBeds());
        if (selected == null) return result;

        List<ApartmentRoomVO> rooms = apartmentMapper.findRooms(
                selected.getId(), blankToNull(keyword), floorNo, normalizedOccupancy);
        List<Long> roomIds = rooms.stream().map(ApartmentRoomVO::getId).toList();
        Map<Long, List<ApartmentBedVO>> bedMap = new LinkedHashMap<>();
        if (!roomIds.isEmpty()) {
            for (ApartmentBedVO bed : apartmentMapper.findBedsByRoomIds(roomIds)) {
                bedMap.computeIfAbsent(bed.getRoomId(), ignored -> new ArrayList<>()).add(bed);
            }
        }

        Map<Integer, ApartmentFloorVO> floorMap = new LinkedHashMap<>();
        for (ApartmentRoomVO room : rooms) {
            room.setStatusText(Integer.valueOf(1).equals(room.getStatus()) ? "停用" : "正常");
            room.setBeds(bedMap.getOrDefault(room.getId(), List.of()));
            ApartmentFloorVO floor = floorMap.computeIfAbsent(room.getFloorNo(), number -> {
                ApartmentFloorVO value = new ApartmentFloorVO();
                value.setFloorNo(number);
                value.setRoomCount(0L);
                value.setBedCount(0L);
                value.setOccupiedCount(0L);
                return value;
            });
            floor.getRooms().add(room);
            floor.setRoomCount(floor.getRoomCount() + 1);
            floor.setBedCount(floor.getBedCount() + room.getBeds().size());
            floor.setOccupiedCount(floor.getOccupiedCount() + room.getOccupiedCount());
        }
        result.setFloors(new ArrayList<>(floorMap.values()));
        return result;
    }

    @Override
    @Transactional
    public Long createBuilding(ApartmentBuildingSave dto) {
        String code = dto.getBuildingCode().trim();
        ApartmentBuilding conflict = apartmentMapper.findBuildingByCodeActive(code);
        if (conflict != null) {
            throw new BusinessException("楼栋编码 " + code + " 已被楼栋「" + conflict.getBuildingName() + "」(id=" + conflict.getId() + ")占用");
        }
        ApartmentBuilding building = toBuilding(dto);
        building.setBuildingCode(code);
        try {
            apartmentMapper.insertBuilding(building);
        } catch (DuplicateKeyException e) {
            ApartmentBuilding owner = apartmentMapper.findBuildingByCodeActiveForShare(code);
            throw new BusinessException("楼栋编码 " + code + " 已被占用: " + (owner == null ? "其他楼栋" : owner.getBuildingName()));
        }
        return building.getId();
    }

    @Override
    @Transactional
    public void updateBuilding(Long id, ApartmentBuildingSave dto) {
        ApartmentBuilding existing = requireBuilding(id);
        if (dto.getFloorCount() != null) {
            List<ApartmentRoomVO> rooms = apartmentMapper.findRooms(id, null, null, "all");
            boolean exceeds = rooms.stream().anyMatch(room -> room.getFloorNo() > dto.getFloorCount());
            if (exceeds) throw new BusinessException("新楼层数不能小于现有房间所在楼层");
        }
        ApartmentBuilding building = toBuilding(dto);
        building.setId(id);
        building.setBuildingCode(existing.getBuildingCode());
        apartmentMapper.updateBuilding(building);
    }

    @Override
    @Transactional
    public void deleteBuilding(Long id) {
        requireBuilding(id);
        if (apartmentMapper.countRoomsByBuilding(id) > 0) {
            throw new BusinessException("楼栋下仍有房间，不能删除");
        }
        apartmentMapper.softDeleteBuilding(id);
    }

    @Override
    public PageResult<ApartmentBuilding> recycleBuildings(int pageNum, int pageSize) {
        int size = Math.min(100, Math.max(1, pageSize));
        int page = Math.max(1, pageNum);
        long offset = (long) (page - 1) * size;
        return new PageResult<>(apartmentMapper.countRecycleBuildings(), apartmentMapper.findRecycleBuildings(offset, size));
    }

    @Override
    @Transactional
    public void restoreBuilding(Long id) {
        ApartmentBuilding old = apartmentMapper.findBuildingByIdAny(id);
        if (old == null || old.getDeleted() != 1) throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        ApartmentBuilding owner = apartmentMapper.findBuildingByCodeActive(old.getBuildingCode());
        if (owner != null) throw new BusinessException(ErrorCode.BAD_REQUEST, "楼栋编码已被楼栋「" + owner.getBuildingName() + "」(id=" + owner.getId() + ")占用");
        try {
            if (apartmentMapper.restoreBuilding(id) == 0) throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        } catch (DuplicateKeyException e) {
            ApartmentBuilding current = apartmentMapper.findBuildingByCodeActiveForShare(old.getBuildingCode());
            throw new BusinessException(ErrorCode.BAD_REQUEST, "楼栋编码已被占用: " + (current == null ? "其他楼栋" : current.getBuildingName()));
        }
    }

    @Override
    @Transactional
    public void hardDeleteBuilding(Long id) {
        ApartmentBuilding building = apartmentMapper.findBuildingByIdAny(id);
        if (building == null || building.getDeleted() != 1) throw new BusinessException(ErrorCode.NOT_FOUND, "已删除楼栋不存在: id=" + id);
        if (apartmentMapper.countAnyRoomsByBuilding(id) > 0) throw new BusinessException(ErrorCode.BAD_REQUEST, "楼栋下仍有房间记录，请先彻底删除这些房间");
        apartmentMapper.hardDeleteBuilding(id);
    }

    @Override
    @Transactional
    public Long createRoom(ApartmentRoomSave dto) {
        ApartmentBuilding building = requireBuilding(dto.getBuildingId());
        validateFloor(building, dto.getFloorNo());
        String roomNo = dto.getRoomNo().trim();
        ApartmentRoom conflict = apartmentMapper.findRoomByBuildingAndNoAny(dto.getBuildingId(), roomNo);
        if (conflict != null && conflict.getDeleted() == 0) {
            throw new BusinessException("该楼栋房间号 " + roomNo + " 已被房间(id=" + conflict.getId() + ")占用");
        }
        if (conflict != null) {
            restoreRoom(conflict.getId());
            updateRoom(conflict.getId(), dto);
            return conflict.getId();
        }
        ApartmentRoom room = toRoom(dto);
        try {
            apartmentMapper.insertRoom(room);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("该楼栋房间号 " + roomNo + " 已被占用，请刷新后重试");
        }
        for (int index = 1; index <= room.getCapacity(); index++) {
            apartmentMapper.insertBed(room.getId(), String.valueOf(index));
        }
        return room.getId();
    }

    @Override
    @Transactional
    public void updateRoom(Long id, ApartmentRoomSave dto) {
        ApartmentRoom existing = requireRoom(id);
        if (!existing.getBuildingId().equals(dto.getBuildingId())) {
            throw new BusinessException("房间创建后不能更换所属楼栋");
        }
        ApartmentBuilding building = requireBuilding(existing.getBuildingId());
        validateFloor(building, dto.getFloorNo());
        String roomNo = dto.getRoomNo().trim();
        if (apartmentMapper.countRoomNo(existing.getBuildingId(), roomNo, id) > 0) {
            throw new BusinessException("该楼栋房间号已存在: " + roomNo);
        }
        if (dto.getCapacity() < existing.getCapacity()) {
            throw new BusinessException("暂不支持减少床位数，可停用房间后重新规划");
        }
        ApartmentRoom room = toRoom(dto);
        room.setId(id);
        apartmentMapper.updateRoom(room);
        for (int index = existing.getCapacity() + 1; index <= room.getCapacity(); index++) {
            apartmentMapper.insertBed(id, String.valueOf(index));
        }
    }

    @Override
    @Transactional
    public void deleteRoom(Long id) {
        requireRoom(id);
        if (apartmentMapper.countOccupiedByRoom(id) > 0) {
            throw new BusinessException("房间仍有入住学生，不能删除");
        }
        apartmentMapper.softDeleteRoom(id);
    }

    @Override
    public PageResult<ApartmentRoom> recycleRooms(int pageNum, int pageSize) {
        int size = Math.min(100, Math.max(1, pageSize));
        int page = Math.max(1, pageNum);
        long offset = (long) (page - 1) * size;
        return new PageResult<>(apartmentMapper.countRecycleRooms(), apartmentMapper.findRecycleRooms(offset, size));
    }

    @Override
    @Transactional
    public void restoreRoom(Long id) {
        ApartmentRoom old = apartmentMapper.findRoomByIdAny(id);
        if (old == null || old.getDeleted() != 1) throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        ApartmentRoom owner = apartmentMapper.findRoomByBuildingAndNoActive(old.getBuildingId(), old.getRoomNo());
        if (owner != null) throw new BusinessException(ErrorCode.BAD_REQUEST, "房间号已被在用房间(id=" + owner.getId() + ")占用");
        try {
            if (apartmentMapper.restoreRoom(id) == 0) throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "房间号已被占用，请刷新后重试");
        }
        List<String> existing = apartmentMapper.findBedNumbers(id);
        for (int bed = 1; bed <= old.getCapacity(); bed++) {
            String number = String.valueOf(bed);
            if (!existing.contains(number)) apartmentMapper.insertBed(id, number);
        }
    }

    @Override
    @Transactional
    public void hardDeleteRoom(Long id) {
        ApartmentRoom room = apartmentMapper.findRoomByIdAny(id);
        if (room == null || room.getDeleted() != 1) throw new BusinessException(ErrorCode.NOT_FOUND, "已删除房间不存在: id=" + id);
        if (apartmentMapper.countOccupiedByRoom(id) > 0) throw new BusinessException(ErrorCode.BAD_REQUEST, "房间仍有关联入住记录，不能彻底删除");
        apartmentMapper.hardDeleteBedsByRoom(id);
        apartmentMapper.hardDeleteRoom(id);
    }

    @Override
    public List<ApartmentStudentOptionVO> studentOptions(String keyword) {
        return apartmentMapper.findStudentOptions(blankToNull(keyword));
    }

    @Override
    @Transactional
    public void assign(Long bedId, ApartmentBedAssign dto) {
        ApartmentBedDetailVO bed = requireBed(bedId);
        if (bed.getStudentId() != null) throw new BusinessException("该床位已有人入住");
        if (Integer.valueOf(1).equals(bed.getBedStatus())
                || Integer.valueOf(1).equals(bed.getRoomStatus())
                || Integer.valueOf(1).equals(bed.getBuildingStatus())) {
            throw new BusinessException("楼栋、房间或床位已停用，不能办理入住");
        }
        ApartmentStudentOptionVO student = apartmentMapper.findStudentOptionById(dto.getStudentId());
        if (student == null) throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在或当前不在读");
        if (apartmentMapper.countStudentAssignment(student.getId()) > 0) {
            throw new BusinessException("该学生已有床位，不能重复入住");
        }
        if (!Integer.valueOf(0).equals(bed.getGenderLimit())
                && !bed.getGenderLimit().equals(student.getGender())) {
            throw new BusinessException("学生性别与楼栋入住限制不符");
        }
        if (apartmentMapper.assignBed(bedId, student.getId()) == 0) {
            throw new BusinessException("床位状态已变化，请刷新后重试");
        }
        apartmentMapper.updateStudentDorm(student.getId(), bed.getBuildingName(), bed.getRoomNo());
    }

    @Override
    @Transactional
    public void unassign(Long bedId) {
        ApartmentBedDetailVO bed = requireBed(bedId);
        if (bed.getStudentId() == null) throw new BusinessException("该床位当前无人入住");
        if (apartmentMapper.unassignBed(bedId, bed.getStudentId()) == 0) {
            throw new BusinessException("床位状态已变化，请刷新后重试");
        }
        apartmentMapper.updateStudentDorm(bed.getStudentId(), null, null);
    }

    @Override
    public ApartmentStudentDetailVO studentDetail(Long studentId) {
        ApartmentStudentDetailVO detail = apartmentMapper.findStudentDetailById(studentId);
        if (detail == null) throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在");
        detail.setGenderText(switch (detail.getGender() == null ? 0 : detail.getGender()) {
            case 1 -> "男";
            case 2 -> "女";
            default -> "未知";
        });
        detail.setStatusText(switch (detail.getStatus() == null ? -1 : detail.getStatus()) {
            case 0 -> "在读";
            case 1 -> "休学";
            case 2 -> "退学";
            case 3 -> "毕业";
            case 4 -> "入伍保留学籍";
            default -> "未知";
        });
        detail.setPhone(detail.getPhone());
        return detail;
    }

    @Override
    public List<ApartmentBedOptionVO> bedOptions(Long studentId, String keyword) {
        ApartmentStudentDetailVO student = studentDetail(studentId);
        ApartmentBedDetailVO source = apartmentMapper.findBedByStudent(studentId);
        if (source == null) throw new BusinessException("该学生当前没有床位，请使用办理入住");
        return apartmentMapper.findBedOptions(source.getBedId(), blankToNull(keyword)).stream()
                .filter(target -> genderAllowed(target.getGenderLimit(), student.getGender()))
                // 互换时，对方学生也必须满足当前楼栋的性别限制。
                .filter(target -> target.getOccupiedStudentId() == null
                        || genderAllowed(source.getGenderLimit(), target.getOccupiedStudentGender()))
                .toList();
    }

    @Override
    @Transactional
    public void relocate(Long studentId, ApartmentRelocate dto) {
        ApartmentStudentDetailVO student = studentDetail(studentId);
        ApartmentBedDetailVO source = apartmentMapper.findBedByStudent(studentId);
        if (source == null) throw new BusinessException("该学生当前没有床位，请使用办理入住");
        ApartmentBedDetailVO target = requireBed(dto.getTargetBedId());
        if (source.getBedId().equals(target.getBedId())) throw new BusinessException("目标床位与当前床位相同");
        ensureBedAvailable(target);
        if (!genderAllowed(target.getGenderLimit(), student.getGender())) {
            throw new BusinessException("学生性别与目标楼栋入住限制不符");
        }

        Long targetStudentId = target.getStudentId();
        if (targetStudentId != null) {
            ApartmentStudentDetailVO targetStudent = studentDetail(targetStudentId);
            if (!genderAllowed(source.getGenderLimit(), targetStudent.getGender())) {
                throw new BusinessException("对方学生性别与当前楼栋入住限制不符，不能互换");
            }
        }

        // 唯一键约束要求先腾空双方床位，再按目标重新绑定；任一步失败由事务整体回滚。
        if (apartmentMapper.unassignBed(source.getBedId(), studentId) == 0) {
            throw new BusinessException("当前床位状态已变化，请刷新后重试");
        }
        if (targetStudentId != null && apartmentMapper.unassignBed(target.getBedId(), targetStudentId) == 0) {
            throw new BusinessException("目标床位状态已变化，请刷新后重试");
        }
        if (apartmentMapper.assignBed(target.getBedId(), studentId) == 0) {
            throw new BusinessException("目标床位状态已变化，请刷新后重试");
        }
        apartmentMapper.updateStudentDorm(studentId, target.getBuildingName(), target.getRoomNo());

        if (targetStudentId != null) {
            if (apartmentMapper.assignBed(source.getBedId(), targetStudentId) == 0) {
                throw new BusinessException("原床位状态已变化，请刷新后重试");
            }
            apartmentMapper.updateStudentDorm(targetStudentId, source.getBuildingName(), source.getRoomNo());
        }
    }

    @Override
    public ApartmentImportResult importExcel(InputStream inputStream) {
        ApartmentImportListener listener = new ApartmentImportListener();
        try {
            EasyExcel.read(inputStream, ApartmentBedRow.class, listener)
                    .sheet()
                    .headRowNumber(1)
                    .doRead();
        } catch (Exception e) {
            log.error("公寓床位导入 Excel 读取失败", e);
            throw new BusinessException("Excel 读取失败，请确认使用床位安排入住模板");
        }
        ApartmentImportResult result = listener.result;
        if (result.getTotal() == 0) {
            throw new BusinessException("Excel 中没有可导入的数据");
        }
        result.setMode("IMPORT");
        result.setCommitted(true);
        result.setPartialSuccess(result.getSuccess() > 0 && result.getFail() > 0);
        return result;
    }

    @Override
    @Transactional
    public void importOne(ApartmentBedRow row) {
        String studentNo = requireText(row.getStudentNo(), "学工号不能为空");
        ApartmentStudentOptionVO student = apartmentMapper.findStudentOptionByNo(studentNo);
        if (student == null) throw new BusinessException("未找到在读学生: " + studentNo);
        String studentName = blankToNull(row.getStudentName());
        if (studentName != null && !studentName.equals(student.getName())) {
            throw new BusinessException("姓名与学工号不匹配");
        }

        ImportLocation location = parseLocation(row);
        ApartmentBuilding building = findOrCreateBuilding(location.building(), location.floorNo());
        ApartmentRoom room = findOrCreateRoom(building, location);
        ApartmentBedDetailVO target = apartmentMapper.findBedByRoomAndNo(room.getId(), location.bedNo());
        if (target == null) {
            apartmentMapper.insertBed(room.getId(), location.bedNo());
            target = apartmentMapper.findBedByRoomAndNo(room.getId(), location.bedNo());
        }
        if (target.getStudentId() != null && !target.getStudentId().equals(student.getId())) {
            throw new BusinessException("目标床位已由其他学生入住");
        }
        if (!genderAllowed(building.getGenderLimit(), student.getGender())) {
            throw new BusinessException("学生性别与楼栋入住限制不符");
        }
        if (target.getStudentId() != null) return; // 同一学生同一床位，重复导入保持幂等。

        ApartmentBedDetailVO source = apartmentMapper.findBedByStudent(student.getId());
        if (source != null) apartmentMapper.unassignBed(source.getBedId(), student.getId());
        if (apartmentMapper.assignBed(target.getBedId(), student.getId()) == 0) {
            throw new BusinessException("目标床位状态已变化，请重试");
        }
        apartmentMapper.updateStudentDorm(student.getId(), building.getBuildingName(), room.getRoomNo());
    }

    @Override
    @Transactional
    public void autoBindDorm(Long studentId, String dormBuilding, String dormRoom) {
        String buildingName = blankToNull(dormBuilding);
        String roomNo = blankToNull(dormRoom);
        if (studentId == null || buildingName == null || roomNo == null) return;
        // 非在读学生不占床位；宿舍文本仍保留在学生档案里
        ApartmentStudentOptionVO student = apartmentMapper.findStudentOptionById(studentId);
        if (student == null) return;
        bindDorm(studentId, student.getGender(), buildingName, roomNo, false);
    }

    @Override
    @Transactional
    public void syncDormEdit(Long studentId, String dormBuilding, String dormRoom) {
        if (studentId == null) return;
        // 学生编辑的 PUT 语义：null=本次未改宿舍（保持原状）；空串=清空（退床）；非空=按文本绑床/换床
        String rawBuilding = dormBuilding == null ? null : dormBuilding.trim();
        String rawRoom = dormRoom == null ? null : dormRoom.trim();
        if (rawBuilding == null && rawRoom == null) return;
        boolean buildingGiven = rawBuilding != null && !rawBuilding.isEmpty();
        boolean roomGiven = rawRoom != null && !rawRoom.isEmpty();
        if (buildingGiven != roomGiven) {
            throw new BusinessException("宿舍楼栋与房间号需同时填写或同时清空");
        }
        ApartmentBedDetailVO current = apartmentMapper.findBedByStudent(studentId);
        if (!buildingGiven) {
            // 清空宿舍：退床 + 清档案冗余文本（文本列由本模块单点维护，学生编辑不再直写）
            if (current != null && apartmentMapper.unassignBed(current.getBedId(), studentId) == 0) {
                throw new BusinessException("床位释放失败，请刷新后重试");
            }
            apartmentMapper.clearStudentDorm(studentId);
            return;
        }
        // 编辑口径与导入相反：文本优先，床位不一致时换床（relocate=true）
        ApartmentStudentOptionVO student = apartmentMapper.findStudentOptionById(studentId);
        if (student == null) {
            // 非在读（停用/软删）学生不占床位：只保留档案文本，不动床位
            apartmentMapper.updateStudentDorm(studentId, rawBuilding, rawRoom);
            return;
        }
        bindDorm(studentId, student.getGender(), rawBuilding, rawRoom, true);
    }

    @Override
    @Transactional
    public void releaseBed(Long studentId) {
        if (studentId == null) return;
        ApartmentBedDetailVO bed = apartmentMapper.findBedByStudent(studentId);
        if (bed != null && apartmentMapper.unassignBed(bed.getBedId(), studentId) == 0) {
            throw new BusinessException("床位释放失败，请刷新后重试");
        }
        apartmentMapper.clearStudentDorm(studentId);
    }

    /**
     * 床位绑定公共链路：楼栋/房间不存在则自动创建 → 校验停用与性别限制 →
     * （relocate 时）退旧床 → 占新床 → 把楼栋/房间文本回写学生档案。
     *
     * @param relocate 已有床位但与目标房间不一致时是否换床：
     *                 false = 导入/建档口径「床位为准」不动已办入住；
     *                 true  = 学生编辑口径「文本为准」跟随文本搬迁。
     */
    private void bindDorm(Long studentId, Integer gender, String buildingName, String roomNo, boolean relocate) {
        int floorNo = inferFloor(roomNo);
        ApartmentBuilding building = findOrCreateBuilding(buildingName, floorNo);
        if (Integer.valueOf(1).equals(building.getStatus())) {
            throw new BusinessException("楼栋「" + building.getBuildingName() + "」已停用，无法自动分配宿舍");
        }
        if (!genderAllowed(building.getGenderLimit(), gender)) {
            throw new BusinessException("学生性别与楼栋「" + building.getBuildingName() + "」的入住限制不符");
        }
        ApartmentRoom room = findOrCreateDormRoom(building, roomNo, floorNo);
        if (Integer.valueOf(1).equals(room.getStatus())) {
            throw new BusinessException("房间「" + room.getRoomNo() + "」已停用，无法自动分配宿舍");
        }

        ApartmentBedDetailVO current = apartmentMapper.findBedByStudent(studentId);
        if (current != null) {
            if (current.getRoomId().equals(room.getId())) {
                apartmentMapper.updateStudentDorm(studentId, building.getBuildingName(), room.getRoomNo());
                return;
            }
            if (!relocate) {
                // 已在公寓模块办理过入住：以床位安排为准，不自动搬迁
                return;
            }
            if (apartmentMapper.unassignBed(current.getBedId(), studentId) == 0) {
                throw new BusinessException("原床位释放失败，请刷新后重试");
            }
        }
        Long bedId = apartmentMapper.findFirstVacantBedId(room.getId());
        if (bedId == null) bedId = appendBed(room);
        if (bedId == null || apartmentMapper.assignBed(bedId, studentId) == 0) {
            throw new BusinessException("床位分配失败，请刷新后重试");
        }
        apartmentMapper.updateStudentDorm(studentId, building.getBuildingName(), room.getRoomNo());
    }

    @Override
    public List<ApartmentBedRow> buildExportRows(Long buildingId) {
        if (buildingId != null) requireBuilding(buildingId);
        return apartmentMapper.buildExportRows(buildingId);
    }

    private ApartmentBuilding requireBuilding(Long id) {
        ApartmentBuilding building = id == null ? null : apartmentMapper.findBuildingById(id);
        if (building == null) throw new BusinessException(ErrorCode.NOT_FOUND, "楼栋不存在");
        return building;
    }

    private ApartmentRoom requireRoom(Long id) {
        ApartmentRoom room = id == null ? null : apartmentMapper.findRoomById(id);
        if (room == null) throw new BusinessException(ErrorCode.NOT_FOUND, "房间不存在");
        return room;
    }

    private ApartmentBedDetailVO requireBed(Long id) {
        ApartmentBedDetailVO bed = id == null ? null : apartmentMapper.findBedDetail(id);
        if (bed == null) throw new BusinessException(ErrorCode.NOT_FOUND, "床位不存在");
        return bed;
    }

    private void ensureBedAvailable(ApartmentBedDetailVO bed) {
        if (Integer.valueOf(1).equals(bed.getBedStatus())
                || Integer.valueOf(1).equals(bed.getRoomStatus())
                || Integer.valueOf(1).equals(bed.getBuildingStatus())) {
            throw new BusinessException("目标楼栋、房间或床位已停用");
        }
    }

    private boolean genderAllowed(Integer limit, Integer gender) {
        return limit == null || limit == 0 || limit.equals(gender);
    }

    private ApartmentBuilding findOrCreateBuilding(String name, int floorNo) {
        ApartmentBuilding building = apartmentMapper.findBuildingByCodeOrName(name);
        if (building == null) {
            ApartmentBuilding created = new ApartmentBuilding();
            // 长名称用稳定哈希生成编码，避免直接截断导致不同楼栋前 20 字相同而撞唯一键。
            created.setBuildingCode(name.length() <= 20 ? name : "AUTO-" + Integer.toHexString(name.hashCode()));
            created.setBuildingName(name);
            created.setGenderLimit(0);
            created.setFloorCount(Math.max(1, floorNo));
            created.setStatus(0);
            created.setSort(0);
            try {
                apartmentMapper.insertBuilding(created);
                return created;
            } catch (DuplicateKeyException e) {
                // 并发导入同时创建同名楼栋：改为复用先提交的那一条，不重复生成
                building = apartmentMapper.findBuildingByCodeOrNameForShare(name);
                if (building == null) throw new BusinessException("楼栋创建冲突，请重试: " + name);
            }
        }
        apartmentMapper.raiseBuildingFloorCount(building.getId(), floorNo);
        building.setFloorCount(Math.max(building.getFloorCount(), floorNo));
        return building;
    }

    private ApartmentRoom findOrCreateRoom(ApartmentBuilding building, ImportLocation location) {
        ApartmentRoom room = apartmentMapper.findRoomByBuildingAndNo(building.getId(), location.roomNo());
        int desiredCapacity = Math.max(4, parsePositiveInt(location.bedNo(), 4));
        if (room == null) {
            try {
                return createRoomWithBeds(building.getId(), location.roomNo(), location.floorNo(), desiredCapacity);
            } catch (DuplicateKeyException e) {
                // 并发导入同时创建同一房间：改为复用先提交的那一条，不重复生成
                room = apartmentMapper.findRoomByBuildingAndNoForShare(building.getId(), location.roomNo());
                if (room == null) throw new BusinessException("房间创建冲突，请重试: " + location.roomNo());
            }
        }
        if (!room.getFloorNo().equals(location.floorNo())) {
            throw new BusinessException("房间已存在，但模板楼层与系统记录不一致");
        }
        if (desiredCapacity > room.getCapacity()) {
            int previous = room.getCapacity();
            room.setCapacity(desiredCapacity);
            apartmentMapper.updateRoom(room);
            for (int index = previous + 1; index <= desiredCapacity; index++) {
                apartmentMapper.insertBed(room.getId(), String.valueOf(index));
            }
        }
        return room;
    }

    /** 学生宿舍文本绑定用：房间不存在时按默认 4 人间创建，存在则直接复用。 */
    private ApartmentRoom findOrCreateDormRoom(ApartmentBuilding building, String roomNo, int floorNo) {
        ApartmentRoom room = apartmentMapper.findRoomByBuildingAndNo(building.getId(), roomNo);
        if (room != null) return room;
        try {
            return createRoomWithBeds(building.getId(), roomNo, floorNo, 4);
        } catch (DuplicateKeyException e) {
            // 并发导入同时创建同一房间：改为复用先提交的那一条，不重复生成
            room = apartmentMapper.findRoomByBuildingAndNoForShare(building.getId(), roomNo);
            if (room == null) throw new BusinessException("房间创建冲突，请重试: " + roomNo);
            return room;
        }
    }

    private ApartmentRoom createRoomWithBeds(Long buildingId, String roomNo, int floorNo, int capacity) {
        ApartmentRoom room = new ApartmentRoom();
        room.setBuildingId(buildingId);
        room.setRoomNo(roomNo);
        room.setFloorNo(floorNo);
        room.setCapacity(capacity);
        room.setRoomType("标准间");
        room.setStatus(0);
        apartmentMapper.insertRoom(room);
        for (int index = 1; index <= capacity; index++) {
            apartmentMapper.insertBed(room.getId(), String.valueOf(index));
        }
        return room;
    }

    /** 房间床位已满时按顺序补一张床，保证导入不缺床位。 */
    private Long appendBed(ApartmentRoom room) {
        List<String> existing = apartmentMapper.findBedNumbers(room.getId());
        int next = room.getCapacity() + 1;
        while (existing.contains(String.valueOf(next))) next++;
        apartmentMapper.insertBed(room.getId(), String.valueOf(next));
        room.setCapacity(next);
        apartmentMapper.updateRoom(room);
        return apartmentMapper.findFirstVacantBedId(room.getId());
    }

    private int inferFloor(String roomNo) {
        Matcher matcher = ROOM_FLOOR_PREFIX.matcher(roomNo);
        if (!matcher.find()) return 1;
        String digits = matcher.group(1);
        long number = Long.parseLong(digits.length() > 6 ? digits.substring(0, 6) : digits);
        long floor = number / 100;
        return floor >= 1 && floor <= 50 ? (int) floor : 1;
    }

    private ImportLocation parseLocation(ApartmentBedRow row) {
        String building = blankToNull(row.getBuilding());
        String floor = blankToNull(row.getFloor());
        String room = blankToNull(row.getRoom());
        String bed = blankToNull(row.getBed());
        String address = blankToNull(row.getAddress());
        if ((building == null || floor == null || room == null || bed == null) && address != null) {
            String[] parts = address.split("-");
            if (parts.length >= 4) {
                int end = parts.length;
                if (building == null) building = parts[end - 4].trim();
                if (floor == null) floor = parts[end - 3].trim();
                if (room == null) room = parts[end - 2].trim();
                if (bed == null) bed = parts[end - 1].trim();
            }
        }
        building = requireText(building, "楼栋不能为空");
        room = requireText(room, "房间不能为空");
        bed = requireText(bed, "床位不能为空").replace("号床", "").trim();
        int floorNo = parsePositiveInt(requireText(floor, "楼层不能为空"), -1);
        if (floorNo < 1 || floorNo > 50) throw new BusinessException("楼层格式错误");
        if (bed.isEmpty()) throw new BusinessException("床位格式错误");
        return new ImportLocation(building, floorNo, room, bed);
    }

    private int parsePositiveInt(String value, int fallback) {
        try {
            int number = Integer.parseInt(value.replaceAll("[^0-9]", ""));
            return number > 0 ? number : fallback;
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private String requireText(String value, String message) {
        String normalized = blankToNull(value);
        if (normalized == null) throw new BusinessException(message);
        return normalized;
    }

    /** 流式处理床位导入，避免将整个工作簿加载到内存。每行独立提交，失败行继续处理。 */
    private final class ApartmentImportListener extends AnalysisEventListener<ApartmentBedRow> {
        private final ApartmentImportResult result = new ApartmentImportResult();

        @Override
        public void invoke(ApartmentBedRow row, AnalysisContext context) {
            int excelRowNum = context.readRowHolder().getRowIndex() + 1;
            result.setTotal(result.getTotal() + 1);
            try {
                apartmentService.importOne(row);
                result.setSuccess(result.getSuccess() + 1);
            } catch (BusinessException e) {
                result.setFail(result.getFail() + 1);
                result.addError(excelRowNum, row == null ? null : row.getStudentNo(), e.getMessage());
            } catch (Exception e) {
                result.setFail(result.getFail() + 1);
                result.addError(excelRowNum, row == null ? null : row.getStudentNo(), "数据冲突，请检查该学生或床位是否重复");
                log.warn("公寓导入第 {} 行处理失败", excelRowNum, e);
            }
        }

        @Override
        public void doAfterAllAnalysed(AnalysisContext context) {
            // 结果在 importExcel 中统一补充提交模式与部分成功状态。
        }
    }

    private record ImportLocation(String building, int floorNo, String roomNo, String bedNo) {}

    private void validateFloor(ApartmentBuilding building, Integer floorNo) {
        if (floorNo == null || floorNo < 1 || floorNo > building.getFloorCount()) {
            throw new BusinessException("房间楼层必须在 1~" + building.getFloorCount() + " 层之间");
        }
    }

    private ApartmentBuilding toBuilding(ApartmentBuildingSave dto) {
        ApartmentBuilding building = new ApartmentBuilding();
        building.setBuildingName(dto.getBuildingName().trim());
        building.setGenderLimit(dto.getGenderLimit() == null ? 0 : dto.getGenderLimit());
        building.setFloorCount(dto.getFloorCount() == null ? 1 : dto.getFloorCount());
        building.setManagerName(blankToNull(dto.getManagerName()));
        building.setManagerPhone(blankToNull(dto.getManagerPhone()));
        building.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
        building.setSort(dto.getSort() == null ? 0 : dto.getSort());
        return building;
    }

    private ApartmentRoom toRoom(ApartmentRoomSave dto) {
        ApartmentRoom room = new ApartmentRoom();
        room.setBuildingId(dto.getBuildingId());
        room.setRoomNo(dto.getRoomNo().trim());
        room.setFloorNo(dto.getFloorNo());
        room.setCapacity(dto.getCapacity());
        room.setRoomType(dto.getRoomType().trim());
        room.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
        room.setRemark(blankToNull(dto.getRemark()));
        return room;
    }

    private void fillBuildingText(ApartmentBuildingVO building) {
        building.setGenderLimitText(switch (building.getGenderLimit()) {
            case 1 -> "男生公寓";
            case 2 -> "女生公寓";
            default -> "不限性别";
        });
        building.setStatusText(Integer.valueOf(1).equals(building.getStatus()) ? "停用" : "正常");
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

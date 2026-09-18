package com.kk.stumanager.modules.apartment.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.modules.apartment.dto.ApartmentBedAssign;
import com.kk.stumanager.modules.apartment.dto.ApartmentBuildingSave;
import com.kk.stumanager.modules.apartment.dto.ApartmentRoomSave;
import com.kk.stumanager.modules.apartment.entity.ApartmentBuilding;
import com.kk.stumanager.modules.apartment.entity.ApartmentRoom;
import com.kk.stumanager.modules.apartment.mapper.ApartmentMapper;
import com.kk.stumanager.modules.apartment.service.ApartmentService;
import com.kk.stumanager.modules.apartment.vo.ApartmentBedDetailVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentBedVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentBuildingVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentFloorVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentOverviewVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentRoomVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentStudentOptionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 公寓管理业务实现。 */
@Service
@RequiredArgsConstructor
public class ApartmentServiceImpl implements ApartmentService {

    private static final List<String> OCCUPANCY_VALUES = List.of("all", "vacant", "partial", "full");

    private final ApartmentMapper apartmentMapper;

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
        if (apartmentMapper.countBuildingCode(code, null) > 0) {
            throw new BusinessException("楼栋编码已存在: " + code);
        }
        ApartmentBuilding building = toBuilding(dto);
        building.setBuildingCode(code);
        apartmentMapper.insertBuilding(building);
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
    @Transactional
    public Long createRoom(ApartmentRoomSave dto) {
        ApartmentBuilding building = requireBuilding(dto.getBuildingId());
        validateFloor(building, dto.getFloorNo());
        String roomNo = dto.getRoomNo().trim();
        if (apartmentMapper.countRoomNo(dto.getBuildingId(), roomNo, null) > 0) {
            throw new BusinessException("该楼栋房间号已存在: " + roomNo);
        }
        ApartmentRoom room = toRoom(dto);
        apartmentMapper.insertRoom(room);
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
        apartmentMapper.softDeleteBedsByRoom(id);
        apartmentMapper.softDeleteRoom(id);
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

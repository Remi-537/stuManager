package com.kk.stumanager.modules.apartment.service;

import com.kk.stumanager.modules.apartment.dto.ApartmentBedImport;
import com.kk.stumanager.modules.apartment.entity.ApartmentBuilding;
import com.kk.stumanager.modules.apartment.dto.ApartmentBuildingSave;
import com.kk.stumanager.modules.apartment.dto.ApartmentRoomSave;
import com.kk.stumanager.modules.apartment.mapper.ApartmentMapper;
import com.kk.stumanager.modules.apartment.vo.ApartmentOverviewVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentStudentOptionVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/** 公寓管理核心流程测试。 */
@SpringBootTest
@Transactional
@DisplayName("公寓管理服务测试")
class ApartmentServiceTest {

    @Autowired
    private ApartmentService apartmentService;

    @Autowired
    private ApartmentMapper apartmentMapper;

    @Test
    @DisplayName("导入床位安排时自动创建不存在的楼栋房间和床位")
    void importOne_shouldCreateMissingHousing() {
        ApartmentStudentOptionVO student = apartmentService.studentOptions(null).stream()
                .findFirst().orElseThrow();
        String buildingName = "自动导入测试楼" + System.currentTimeMillis();

        ApartmentBedImport row = new ApartmentBedImport();
        row.setStudentNo(student.getStudentNo());
        row.setStudentName(student.getName());
        row.setBuilding(buildingName);
        row.setFloor("7");
        row.setRoom("701");
        row.setBed("6号床");

        apartmentService.importOne(row);

        ApartmentBuilding building = apartmentMapper.findBuildingByCodeOrName(buildingName);
        assertThat(building).isNotNull();
        assertThat(building.getFloorCount()).isGreaterThanOrEqualTo(7);
        ApartmentOverviewVO overview = apartmentService.overview(building.getId(), null, null, "all");
        assertThat(overview.getFloors()).hasSize(1);
        assertThat(overview.getFloors().get(0).getRooms().get(0).getBeds()).hasSize(6);
        assertThat(overview.getFloors().get(0).getRooms().get(0).getBeds())
                .anyMatch(bed -> bed.getResident() != null
                        && student.getId().equals(bed.getResident().getStudentId()));
    }

    @Test
    @DisplayName("删除空房间后同房号复用原房间和床位记录")
    void createRoomAfterSoftDelete_reusesRoomAndBeds() {
        ApartmentBuildingSave building = new ApartmentBuildingSave();
        String suffix = Long.toString(System.nanoTime());
        building.setBuildingCode("RT" + suffix.substring(suffix.length() - 10));
        building.setBuildingName("复用验证楼栋" + suffix);
        building.setGenderLimit(0);
        building.setFloorCount(3);
        Long buildingId = apartmentService.createBuilding(building);

        ApartmentRoomSave room = new ApartmentRoomSave();
        room.setBuildingId(buildingId);
        room.setRoomNo("R-" + suffix.substring(suffix.length() - 8));
        room.setFloorNo(1);
        room.setCapacity(2);
        room.setRoomType("标准间");
        Long firstId = apartmentService.createRoom(room);
        var bedNumbers = apartmentMapper.findBedNumbers(firstId);
        apartmentService.deleteRoom(firstId);

        Long reusedId = apartmentService.createRoom(room);
        assertThat(reusedId).isEqualTo(firstId);
        assertThat(apartmentMapper.findBedNumbers(reusedId)).containsExactlyInAnyOrderElementsOf(bedNumbers);
    }
}

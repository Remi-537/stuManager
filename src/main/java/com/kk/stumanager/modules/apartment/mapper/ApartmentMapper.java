package com.kk.stumanager.modules.apartment.mapper;

import com.kk.stumanager.modules.apartment.entity.ApartmentBuilding;
import com.kk.stumanager.modules.apartment.entity.ApartmentRoom;
import com.kk.stumanager.modules.apartment.vo.ApartmentBedDetailVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentBedExport;
import com.kk.stumanager.modules.apartment.vo.ApartmentBedOptionVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentBedVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentBuildingVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentRoomVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentStudentOptionVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentStudentDetailVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 公寓管理数据访问。 */
@Mapper
public interface ApartmentMapper {
    List<ApartmentBuildingVO> findBuildings();
    ApartmentBuilding findBuildingById(@Param("id") Long id);
    ApartmentBuilding findBuildingByIdAny(@Param("id") Long id);
    ApartmentBuilding findBuildingByCodeOrName(@Param("value") String value);
    ApartmentBuilding findBuildingByCodeOrNameForShare(@Param("value") String value);
    int countBuildingCode(@Param("code") String code, @Param("excludeId") Long excludeId);
    ApartmentBuilding findBuildingByCodeActive(@Param("code") String code);
    ApartmentBuilding findBuildingByCodeActiveForShare(@Param("code") String code);
    int insertBuilding(ApartmentBuilding building);
    int updateBuilding(ApartmentBuilding building);
    int raiseBuildingFloorCount(@Param("id") Long id, @Param("floorCount") Integer floorCount);
    int softDeleteBuilding(@Param("id") Long id);
    List<ApartmentBuilding> findRecycleBuildings(@Param("offset") long offset, @Param("pageSize") int pageSize);
    long countRecycleBuildings();
    int restoreBuilding(@Param("id") Long id);
    int hardDeleteBuilding(@Param("id") Long id);
    long countAnyRoomsByBuilding(@Param("buildingId") Long buildingId);
    long countAllBuildings();
    long countAllRooms();
    long countAllBeds();
    long countAllOccupiedBeds();

    List<ApartmentRoomVO> findRooms(@Param("buildingId") Long buildingId,
                                    @Param("keyword") String keyword,
                                    @Param("floorNo") Integer floorNo,
                                    @Param("occupancy") String occupancy);
    ApartmentRoom findRoomById(@Param("id") Long id);
    ApartmentRoom findRoomByIdAny(@Param("id") Long id);
    ApartmentRoom findRoomByBuildingAndNoActive(@Param("buildingId") Long buildingId, @Param("roomNo") String roomNo);
    ApartmentRoom findRoomByBuildingAndNo(@Param("buildingId") Long buildingId, @Param("roomNo") String roomNo);
    ApartmentRoom findRoomByBuildingAndNoForShare(@Param("buildingId") Long buildingId, @Param("roomNo") String roomNo);
    int countRoomNo(@Param("buildingId") Long buildingId, @Param("roomNo") String roomNo,
                    @Param("excludeId") Long excludeId);
    ApartmentRoom findRoomByBuildingAndNoAny(@Param("buildingId") Long buildingId, @Param("roomNo") String roomNo);
    int insertRoom(ApartmentRoom room);
    int updateRoom(ApartmentRoom room);
    int softDeleteRoom(@Param("id") Long id);
    List<ApartmentRoom> findRecycleRooms(@Param("offset") long offset, @Param("pageSize") int pageSize);
    long countRecycleRooms();
    int restoreRoom(@Param("id") Long id);
    List<String> findBedNumbers(@Param("roomId") Long roomId);
    int hardDeleteBedsByRoom(@Param("roomId") Long roomId);
    int hardDeleteRoom(@Param("id") Long id);
    long countRoomsByBuilding(@Param("buildingId") Long buildingId);
    long countOccupiedByRoom(@Param("roomId") Long roomId);

    int insertBed(@Param("roomId") Long roomId, @Param("bedNo") String bedNo);
    Long findFirstVacantBedId(@Param("roomId") Long roomId);
    List<ApartmentBedVO> findBedsByRoomIds(@Param("roomIds") List<Long> roomIds);
    ApartmentBedDetailVO findBedDetail(@Param("bedId") Long bedId);
    ApartmentBedDetailVO findBedByStudent(@Param("studentId") Long studentId);
    ApartmentBedDetailVO findBedByRoomAndNo(@Param("roomId") Long roomId, @Param("bedNo") String bedNo);
    List<ApartmentBedOptionVO> findBedOptions(@Param("excludeBedId") Long excludeBedId,
                                              @Param("keyword") String keyword);
    int assignBed(@Param("bedId") Long bedId, @Param("studentId") Long studentId);
    int unassignBed(@Param("bedId") Long bedId, @Param("studentId") Long studentId);

    List<ApartmentStudentOptionVO> findStudentOptions(@Param("keyword") String keyword);
    ApartmentStudentOptionVO findStudentOptionById(@Param("studentId") Long studentId);
    ApartmentStudentOptionVO findStudentOptionByNo(@Param("studentNo") String studentNo);
    ApartmentStudentDetailVO findStudentDetailById(@Param("studentId") Long studentId);
    int countStudentAssignment(@Param("studentId") Long studentId);
    int updateStudentDorm(@Param("studentId") Long studentId,
                          @Param("buildingName") String buildingName,
                          @Param("roomNo") String roomNo);
    /** 清空学生的冗余宿舍文本（退床/删档时调用；本列由公寓模块单点维护，第 80 课） */
    int clearStudentDorm(@Param("studentId") Long studentId);
    List<ApartmentBedExport> buildExportRows(@Param("buildingId") Long buildingId);
}

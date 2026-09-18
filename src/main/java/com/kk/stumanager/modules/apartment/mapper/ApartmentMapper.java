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
    ApartmentBuilding findBuildingByCodeOrName(@Param("value") String value);
    int countBuildingCode(@Param("code") String code, @Param("excludeId") Long excludeId);
    int insertBuilding(ApartmentBuilding building);
    int updateBuilding(ApartmentBuilding building);
    int raiseBuildingFloorCount(@Param("id") Long id, @Param("floorCount") Integer floorCount);
    int softDeleteBuilding(@Param("id") Long id);
    long countAllBuildings();
    long countAllRooms();
    long countAllBeds();
    long countAllOccupiedBeds();

    List<ApartmentRoomVO> findRooms(@Param("buildingId") Long buildingId,
                                    @Param("keyword") String keyword,
                                    @Param("floorNo") Integer floorNo,
                                    @Param("occupancy") String occupancy);
    ApartmentRoom findRoomById(@Param("id") Long id);
    ApartmentRoom findRoomByBuildingAndNo(@Param("buildingId") Long buildingId, @Param("roomNo") String roomNo);
    int countRoomNo(@Param("buildingId") Long buildingId, @Param("roomNo") String roomNo,
                    @Param("excludeId") Long excludeId);
    int insertRoom(ApartmentRoom room);
    int updateRoom(ApartmentRoom room);
    int softDeleteRoom(@Param("id") Long id);
    long countRoomsByBuilding(@Param("buildingId") Long buildingId);
    long countOccupiedByRoom(@Param("roomId") Long roomId);

    int insertBed(@Param("roomId") Long roomId, @Param("bedNo") String bedNo);
    List<ApartmentBedVO> findBedsByRoomIds(@Param("roomIds") List<Long> roomIds);
    ApartmentBedDetailVO findBedDetail(@Param("bedId") Long bedId);
    ApartmentBedDetailVO findBedByStudent(@Param("studentId") Long studentId);
    ApartmentBedDetailVO findBedByRoomAndNo(@Param("roomId") Long roomId, @Param("bedNo") String bedNo);
    List<ApartmentBedOptionVO> findBedOptions(@Param("excludeBedId") Long excludeBedId,
                                              @Param("keyword") String keyword);
    int assignBed(@Param("bedId") Long bedId, @Param("studentId") Long studentId);
    int unassignBed(@Param("bedId") Long bedId, @Param("studentId") Long studentId);
    int softDeleteBedsByRoom(@Param("roomId") Long roomId);

    List<ApartmentStudentOptionVO> findStudentOptions(@Param("keyword") String keyword);
    ApartmentStudentOptionVO findStudentOptionById(@Param("studentId") Long studentId);
    ApartmentStudentOptionVO findStudentOptionByNo(@Param("studentNo") String studentNo);
    ApartmentStudentDetailVO findStudentDetailById(@Param("studentId") Long studentId);
    int countStudentAssignment(@Param("studentId") Long studentId);
    int updateStudentDorm(@Param("studentId") Long studentId,
                          @Param("buildingName") String buildingName,
                          @Param("roomNo") String roomNo);
    List<ApartmentBedExport> buildExportRows(@Param("buildingId") Long buildingId);
}

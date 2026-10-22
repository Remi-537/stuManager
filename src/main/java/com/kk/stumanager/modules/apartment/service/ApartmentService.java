package com.kk.stumanager.modules.apartment.service;

import com.kk.stumanager.modules.apartment.dto.ApartmentBedAssign;
import com.kk.stumanager.modules.apartment.dto.ApartmentBedImport;
import com.kk.stumanager.modules.apartment.dto.ApartmentBuildingSave;
import com.kk.stumanager.modules.apartment.dto.ApartmentImportResult;
import com.kk.stumanager.modules.apartment.dto.ApartmentRelocate;
import com.kk.stumanager.modules.apartment.dto.ApartmentRoomSave;
import com.kk.stumanager.modules.apartment.vo.ApartmentOverviewVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentBedExport;
import com.kk.stumanager.modules.apartment.vo.ApartmentBedOptionVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentStudentDetailVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentStudentOptionVO;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.apartment.entity.ApartmentBuilding;
import com.kk.stumanager.modules.apartment.entity.ApartmentRoom;

import java.io.InputStream;
import java.util.List;

/** 公寓管理业务。 */
public interface ApartmentService {
    ApartmentOverviewVO overview(Long buildingId, String keyword, Integer floorNo, String occupancy);
    Long createBuilding(ApartmentBuildingSave dto);
    void updateBuilding(Long id, ApartmentBuildingSave dto);
    void deleteBuilding(Long id);
    PageResult<ApartmentBuilding> recycleBuildings(int pageNum, int pageSize);
    void restoreBuilding(Long id);
    void hardDeleteBuilding(Long id);
    Long createRoom(ApartmentRoomSave dto);
    void updateRoom(Long id, ApartmentRoomSave dto);
    void deleteRoom(Long id);
    PageResult<ApartmentRoom> recycleRooms(int pageNum, int pageSize);
    void restoreRoom(Long id);
    void hardDeleteRoom(Long id);
    List<ApartmentStudentOptionVO> studentOptions(String keyword);
    void assign(Long bedId, ApartmentBedAssign dto);
    void unassign(Long bedId);
    ApartmentStudentDetailVO studentDetail(Long studentId);
    List<ApartmentBedOptionVO> bedOptions(Long studentId, String keyword);
    void relocate(Long studentId, ApartmentRelocate dto);
    ApartmentImportResult importExcel(InputStream inputStream);
    void importOne(ApartmentBedImport row);
    List<ApartmentBedExport> buildExportRows(Long buildingId);
}

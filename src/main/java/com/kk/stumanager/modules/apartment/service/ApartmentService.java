package com.kk.stumanager.modules.apartment.service;

import com.kk.stumanager.modules.apartment.dto.ApartmentBedAssign;
import com.kk.stumanager.modules.apartment.dto.ApartmentBuildingSave;
import com.kk.stumanager.modules.apartment.dto.ApartmentRoomSave;
import com.kk.stumanager.modules.apartment.vo.ApartmentOverviewVO;
import com.kk.stumanager.modules.apartment.vo.ApartmentStudentOptionVO;

import java.util.List;

/** 公寓管理业务。 */
public interface ApartmentService {
    ApartmentOverviewVO overview(Long buildingId, String keyword, Integer floorNo, String occupancy);
    Long createBuilding(ApartmentBuildingSave dto);
    void updateBuilding(Long id, ApartmentBuildingSave dto);
    void deleteBuilding(Long id);
    Long createRoom(ApartmentRoomSave dto);
    void updateRoom(Long id, ApartmentRoomSave dto);
    void deleteRoom(Long id);
    List<ApartmentStudentOptionVO> studentOptions(String keyword);
    void assign(Long bedId, ApartmentBedAssign dto);
    void unassign(Long bedId);
}

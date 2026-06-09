package com.microgrid.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.microgrid.entity.BatteryData;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BatteryDataMapper extends BaseMapper<BatteryData> {
}

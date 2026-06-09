package com.microgrid.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.microgrid.entity.BatterySystem;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BatterySystemMapper extends BaseMapper<BatterySystem> {
}

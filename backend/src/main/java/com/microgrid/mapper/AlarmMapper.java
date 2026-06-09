package com.microgrid.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.microgrid.entity.Alarm;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AlarmMapper extends BaseMapper<Alarm> {
}

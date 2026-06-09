package com.microgrid.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.microgrid.entity.PvSystem;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PvSystemMapper extends BaseMapper<PvSystem> {
}

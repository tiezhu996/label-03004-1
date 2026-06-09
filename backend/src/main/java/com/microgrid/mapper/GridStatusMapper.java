package com.microgrid.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.microgrid.entity.GridStatus;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface GridStatusMapper extends BaseMapper<GridStatus> {
}

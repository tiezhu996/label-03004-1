package com.microgrid.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.microgrid.entity.User;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<User> {
}

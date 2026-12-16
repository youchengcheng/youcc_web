package com.youcc.blog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.youcc.blog.entity.VisitDaily;

/**
 * 每日 PV 汇总 Mapper。主键为 stat_date（非自增），插入时需自行赋值。
 */
public interface VisitDailyMapper extends BaseMapper<VisitDaily> {
}

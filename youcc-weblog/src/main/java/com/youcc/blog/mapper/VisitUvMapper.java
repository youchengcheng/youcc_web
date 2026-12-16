package com.youcc.blog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.youcc.blog.entity.VisitUv;

/**
 * 每日 UV 去重 Mapper。
 * <p>
 * 表为联合主键，按单主键的 BaseMapper 方法不可用；批量写入建议自定义 SQL 使用
 * {@code INSERT IGNORE} 实现去重。
 */
public interface VisitUvMapper extends BaseMapper<VisitUv> {
}

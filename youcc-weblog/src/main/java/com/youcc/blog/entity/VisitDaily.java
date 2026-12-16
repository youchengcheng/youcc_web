package com.youcc.blog.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * 每日 PV 汇总。stat_date 为主键（无自增 id）。
 * 由定时任务从 Redis 缓冲累加落库。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("visit_daily")
public class VisitDaily implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 统计日期，主键 */
    @TableId(type = IdType.INPUT)
    private LocalDate statDate;

    /** 当日页面浏览量 */
    private Long pv;
}

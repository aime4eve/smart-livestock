package com.smartlivestock.ranch.application.dto;

/**
 * 管理端「牧场分配」页签的扁平明细行（议题 #113）。
 *
 * 前端 tile_admin_api_repository._parseFarmStatus 按顶层 farmName/tileStatus/
 * regionName/lastDownloadAt 键位解析，一行对应一个牧场×区域瓦片关联
 * （farm_tile_task）；区别于 App 端消费的嵌套 regions 数组结构
 * {@link FarmTileStatusDto}。
 */
public record FarmTileAssignmentDto(
        Long farmId,
        String farmName,
        String tileStatus,
        String regionName,
        String lastDownloadAt
) {}

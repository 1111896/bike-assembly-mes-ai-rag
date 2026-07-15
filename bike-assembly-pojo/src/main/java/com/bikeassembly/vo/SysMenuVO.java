package com.bikeassembly.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
public class SysMenuVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 菜单ID */
    private Long menuId;
    /** 父菜单ID */
    private Long parentId;
    /** 菜单名称 */
    private String menuName;
    /** 路由路径 */
    private String path;
    /** 权限标识 */
    private String perms;
    /** 菜单类型 */
    private String menuType;
    /** 排序 */
    private Integer orderNum;
    /** 状态 */
    private String status;
    /** 子菜单（树形结构） */
    private List<SysMenuVO> children;
}

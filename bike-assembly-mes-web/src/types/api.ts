/** 后端统一返回结构 */
export interface ApiResult<T = unknown> {
  code: number
  msg: string
  data: T
}

/** 分页查询参数 */
export interface PageQuery {
  page?: number
  pageSize?: number
}

/** 分页结果 */
export interface PageResult<T> {
  records: T[]
  total: number
  size: number
  current: number
}

// ==================== 系统用户 ====================
export interface SysUser {
  userId?: number
  username: string
  password?: string
  nickname: string
  phone: string
  roleId: number
  status: number
  createTime?: string
}

// ==================== 系统配置 ====================
export interface SysConfig {
  configId?: number
  configKey: string
  configValue: string
  configName: string
  configType: string
  status: number
  updateTime?: string
}

// ==================== 物料 ====================
export interface BaseItem {
  itemId?: number
  itemCode: string
  itemName: string
  itemSpec: string
  itemUnit: string
  itemType: string
  status: number
  createTime?: string
  updateTime?: string
}

// ==================== 设备 ====================
export interface BaseEquipment {
  equipmentId?: number
  equipmentCode: string
  equipmentName: string
  equipmentModel: string
  equipmentType: string
  department: string
  location: string
  status: number
  purchaseDate: string
  createTime?: string
  updateTime?: string
}

// ==================== 工单 ====================
export interface ProWorkOrder {
  orderId?: number
  orderNo: string
  productCode: string
  productName: string
  quantity: number
  status: number
  planStartTime: string
  planEndTime: string
  actualStartTime: string
  actualEndTime: string
  createTime?: string
  updateTime?: string
}

// ==================== 库存 ====================
export interface WmsInventory {
  inventoryId?: number
  itemCode: string
  itemName: string
  warehouseCode: string
  warehouseName: string
  quantity: number
  lockedQuantity: number
  availableQuantity: number
  unit: string
  status: number
  createTime?: string
  updateTime?: string
}

// ==================== 质检单 ====================
export interface QmsInspection {
  inspectionId?: number
  inspectionNo: string
  orderNo: string
  itemCode: string
  itemName: string
  inspectionType: string
  inspectionResult: string
  inspector: string
  inspectionTime: string
  status: number
  remark: string
  createTime?: string
  updateTime?: string
}

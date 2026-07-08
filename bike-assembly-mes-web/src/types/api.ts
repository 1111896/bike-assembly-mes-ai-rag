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
  status: string
  createTime?: string
}

// ==================== 系统配置 ====================
export interface SysConfig {
  configId?: number
  configKey: string
  configValue: string
  configName: string
  configType: string
  status: string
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
  status: string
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
  status: string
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
  status: string
  planStartTime: string
  planEndTime: string
  actualStartTime: string
  actualEndTime: string
  createTime?: string
  updateTime?: string
}

// ==================== 生产工序 ====================
export interface ProWorkProcess {
  processRecordId?: number
  workOrderId?: number
  processId?: number
  equipmentId?: number
  operator: string
  startTime: string
  endTime: string
  reportQty: number
  qcResult: string
  status: string
  createTime?: string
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
  status: string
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
  status: string
  remark: string
  createTime?: string
  updateTime?: string
}

// ==================== 工序 ====================
export interface BaseProcess {
  processId?: number
  processCode: string
  processName: string
  standardMinutes?: number
  status: string
  createTime?: string
}

// ==================== 工作单元 ====================
export interface BaseWorkUnit {
  unitId?: number
  parentId?: number
  unitCode: string
  unitName: string
  unitType: string
  leader?: string
  status: string
  createTime?: string
}

// ==================== 库位 ====================
export interface WmsLocation {
  locationId?: number
  parentId?: number
  locationCode: string
  locationName: string
  locationType: string
  status: string
  createTime?: string
}

// ==================== BOM ====================
export interface BaseBom {
  bomId?: number
  itemId?: number
  bomCode: string
  version: string
  detailsJson: string
  status: string
  createTime?: string
  updateTime?: string
}

// ==================== 工艺路线 ====================
export interface BaseRoute {
  routeId?: number
  itemId?: number
  routeCode: string
  version: string
  stepsJson: string
  status: string
  createTime?: string
  updateTime?: string
}

// ==================== 安灯告警 ====================
export interface AndonAlert {
  alertId?: number
  alertNo: string
  workOrderId?: number
  unitId?: number
  equipmentId?: number
  alertType: string
  alertLevel: string
  status: string
  createTime?: string
  handleTime?: string
}

// ==================== 缺陷 ====================
export interface QmsDefect {
  defectId?: number
  inspectionId?: number
  workOrderId?: number
  processId?: number
  defectType: string
  qty: number
  handleResult: string
  status: string
  createTime?: string
}

// ==================== 质检项 ====================
export interface QmsInspectionItem {
  inspectionItemId?: number
  processId?: number
  itemName: string
  standard: string
  checkMethod: string
  status: string
  createTime?: string
}

// ==================== 库存单据 ====================
export interface WmsStockDoc {
  docId?: number
  docNo: string
  docType: string
  relatedOrderNo: string
  status: string
  detailsJson: string
  createTime?: string
}

// ==================== 设备保养 ====================
export interface EqmMaintenance {
  maintenanceId?: number
  equipmentId?: number
  maintenanceType: string
  planTime: string
  finishTime: string
  responsibleUser: string
  status: string
  remark: string
  createTime?: string
}

// ==================== 设备维修工单 ====================
export interface EqmRepairOrder {
  repairId?: number
  equipmentId?: number
  faultDesc: string
  reportUser: string
  reportTime: string
  repairUser: string
  finishTime: string
  status: string
  resultDesc: string
  createTime?: string
}

// ==================== 角色管理 ====================
export interface SysRole {
  roleId?: number
  roleName: string
  roleKey: string
  status: string
  createTime?: string
}

// ==================== 菜单管理 ====================
export interface SysMenu {
  menuId?: number
  parentId?: number
  menuName: string
  path: string
  perms: string
  menuType: string
  orderNum: number
  status: string
}

// ==================== 操作日志 ====================
export interface SysOperLog {
  logId?: number
  module: string
  operType: string
  operUser: string
  operIp: string
  requestMethod: string
  status: string
  operTime: string
  errorMsg: string
}

// ==================== ERP 同步日志 ====================
export interface ErpSyncLog {
  syncId?: number
  bizType: string
  bizId: string
  syncDirection: string
  syncStatus: string
  requestData: string
  responseData: string
  syncTime: string
}

// ==================== 安全事件 ====================
export interface SafSafetyEvent {
  eventId?: number
  parentId?: number
  eventType: string
  title: string
  level: string
  responsibleUser: string
  status: string
  eventTime: string
  closeTime: string
}

// ==================== 安全培训 ====================
export interface SafTraining {
  trainingId?: number
  trainingTitle: string
  trainingType: string
  trainer: string
  startTime: string
  endTime: string
  usersJson: string
  status: string
}

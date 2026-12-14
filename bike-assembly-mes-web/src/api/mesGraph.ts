import request from './request'

export type MesGraphKind = 'BOM' | 'ROUTE' | 'WORK_ORDER'

export interface MesGraphNode {
  id: string
  name: string
  type: string
  source?: string
}

export interface MesGraphEdge {
  relationId?: string
  source: string
  target: string
  sourceName: string
  targetName: string
  type: string
  documentSource?: string
  evidence?: string
}

export interface MesGraphQueryResult {
  status: 'READY' | 'EMPTY' | 'UNAVAILABLE' | 'ERROR' | string
  message: string
  nodes: MesGraphNode[]
  edges: MesGraphEdge[]
}

const paths: Record<MesGraphKind, (id: number) => string> = {
  BOM: id => `/admin/graph/bom/${id}`,
  ROUTE: id => `/admin/graph/route/${id}`,
  WORK_ORDER: id => `/admin/graph/work-order/${id}`
}

export function getMesGraph(kind: MesGraphKind, id: number) {
  return request.get<MesGraphQueryResult>(paths[kind](id))
}

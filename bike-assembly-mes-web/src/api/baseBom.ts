import request from './request'
import type { BaseBom, PageResult } from '@/types/api'

const BASE = '/admin/base-bom'

export function getBaseBomList(params?: Record<string, unknown>) {
  return request.get<PageResult<BaseBom>>(`${BASE}/list`, { params })
}

export function getBaseBomById(id: number) {
  return request.get(`${BASE}/${id}`)
}

export function createBaseBom(data: BaseBom) {
  return request.post(BASE, data)
}

export function updateBaseBom(id: number, data: BaseBom) {
  return request.put(`${BASE}/${id}`, data)
}

export function deleteBaseBom(id: number) {
  return request.delete(`${BASE}/${id}`)
}

export interface BomImportPreviewRow {
  rowNumber: number
  itemId: number
  bomCode: string
  version: string
  componentCount: number
}

export interface BomImportPreviewError {
  rowNumber: number
  message: string
}

export interface BomImportPreview {
  rowCount: number
  rows: BomImportPreviewRow[]
  errors: BomImportPreviewError[]
}

function excelForm(file: File) {
  const form = new FormData()
  form.append('file', file)
  return form
}

export function previewBaseBomImport(file: File) {
  return request.post<BomImportPreview>(`${BASE}/import/preview`, excelForm(file), {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

export function confirmBaseBomImport(file: File) {
  return request.post<number>(`${BASE}/import/confirm`, excelForm(file), {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

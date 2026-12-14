import request from './request'
import axios from 'axios'

export function getFaceTemplateStatus() {
  return request.get<boolean>('/admin/user/face-template')
}

export function getFaceReadiness() {
  return request.get<FaceReadiness>('/admin/user/face-readiness')
}

export interface FaceReadiness {
  ready: boolean
  enrollmentReady: boolean
  demoMode: boolean
  reason: string
}

export interface FaceReadinessDiagnostics extends FaceReadiness {
  vectorStoreReady: boolean
  encryptionKeyConfigured: boolean
  faceServiceReachable: boolean
  weightsLoaded: boolean
  thresholdCalibrated: boolean
  effectiveThreshold: number
  calibrationStatus: string
}

export function getFaceDiagnostics() {
  return request.get<FaceReadinessDiagnostics>('/admin/user/face-readiness/detail')
}

export interface FaceEvent {
  action: 'ENROLL' | 'UPDATE' | 'REVOKE' | 'LOGIN' | 'SYNC' | 'CLEANUP'
  result: 'SUCCESS' | 'FAILURE'
  operator: string
  occurredAt: string
}

export function getFaceEvents(userId?: number) {
  return request.get<FaceEvent[]>(userId == null ? '/admin/user/face-events' : `/admin/user/${userId}/face-events`)
}

export interface FaceTemplateDetail {
  registered: boolean
  usable: boolean
  indexStatus: 'NONE' | 'PENDING' | 'READY' | 'ERROR' | 'REVOKED'
  cleanupStatus: 'NOT_REQUIRED' | 'PENDING' | 'ERROR' | 'COMPLETED'
  enrollmentSource?: 'ADMIN_UPLOAD' | 'SELF_UPLOAD' | 'SELF_CAMERA'
  updatedAt?: string
  consentedAt?: string
}

export function getFaceTemplateDetail(userId?: number) {
  return request.get<FaceTemplateDetail>(userId == null
    ? '/admin/user/face-template/detail'
    : `/admin/user/${userId}/face-template/detail`)
}

export interface FaceDetection {
  faceCount: number
  boxes: Array<{ x: number; y: number; width: number; height: number }>
  quality: boolean
  code: string
  message: string
}

export async function detectFace(imageBase64: string): Promise<FaceDetection> {
  const baseURL = import.meta.env.DEV ? '' : (import.meta.env.VITE_API_BASE_URL ?? '')
  const response = await axios.post(baseURL + '/admin/user/face-detection', { imageBase64 }, { timeout: 8000 })
  if (response.data?.code !== 1) throw new Error(response.data?.msg || '实时检测暂不可用')
  return response.data.data
}

export function getUserFaceTemplateStatus(userId: number) {
  return request.get<boolean>(`/admin/user/${userId}/face-template`)
}

export function registerUserFaceTemplate(userId: number, data: { images: string[]; consent: boolean }) {
  return request.post<void>(`/admin/user/${userId}/face-template`, data)
}

export function revokeUserFaceTemplate(userId: number) {
  return request.delete<void>(`/admin/user/${userId}/face-template`)
}

export function registerFaceTemplate(data: { imageBase64?: string; images?: string[]; frames?: string[]; consent: boolean }, signal?: AbortSignal) {
  return request.post<void>('/admin/user/face-template', data, { signal })
}

export function revokeFaceTemplate() {
  return request.delete<void>('/admin/user/face-template')
}

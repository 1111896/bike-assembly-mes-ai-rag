import { describe, expect, it } from 'vitest'
import { facePresentation, faceRequestError } from '../facePresentation'
import type { FaceReadiness, FaceReadinessDiagnostics, FaceTemplateDetail } from '@/api/face'

const detail: FaceTemplateDetail = { registered: true, usable: true, indexStatus: 'READY', cleanupStatus: 'NOT_REQUIRED' }
const ready: FaceReadiness = { ready: true, enrollmentReady: true, demoMode: false, reason: '' }

describe('face status reflects both template and system readiness', () => {
  it('does not promise login for an indexed template while login is disabled', () => {
    expect(facePresentation(detail, { ...ready, ready: false }).label).toBe('登录未启用')
    expect(facePresentation(detail, null).label).toBe('登录状态待确认')
    expect(facePresentation(detail, ready).type).toBe('success')
  })
  it('keeps pending and failed templates out of the usable state', () => {
    expect(facePresentation({ ...detail, usable: false, indexStatus: 'PENDING' }, ready).label).toBe('同步中')
    expect(facePresentation({ ...detail, usable: false, indexStatus: 'ERROR' }, ready).label).toBe('同步失败')
  })
  it('shows cleanup even after registration has been revoked', () => {
    for (const cleanupStatus of ['PENDING', 'ERROR', 'COMPLETED'] as const) {
      const state = facePresentation({ ...detail, registered: false, usable: false, cleanupStatus }, ready)
      expect(state.label).toMatch(/清理/)
      expect(state.type).not.toBe('success')
    }
  })
  it('always labels uncalibrated demonstration readiness', () => {
    expect(facePresentation(detail, { ...ready, demoMode: true }).label).toContain('阈值未标定')
    expect(facePresentation(detail, { ...ready, demoMode: true }).type).toBe('warning')
    expect(facePresentation(detail, { ...ready, demoMode: true, thresholdCalibrated: true } as import('@/api/face').FaceReadinessDiagnostics).label).toBe('可以刷脸登录')
  })
  it('explains upload and network failures', () => {
    expect(faceRequestError({ response: { status: 413 } })).toContain('4 MB')
    expect(faceRequestError({ code: 'ECONNABORTED' })).toContain('超时')
  })
  it('does not label calibrated administrator diagnostics as uncalibrated', () => {
    const diagnostics: FaceReadinessDiagnostics = { ...ready, demoMode: true, thresholdCalibrated: true, vectorStoreReady: true, encryptionKeyConfigured: true, faceServiceReachable: true, weightsLoaded: true, effectiveThreshold: .6, calibrationStatus: 'CALIBRATED' }
    expect(facePresentation(detail, diagnostics).label).toBe('可以刷脸登录')
  })
})

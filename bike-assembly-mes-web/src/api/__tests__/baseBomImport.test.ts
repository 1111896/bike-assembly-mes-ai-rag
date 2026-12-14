import { beforeEach, describe, expect, it, vi } from 'vitest'
import request from '../request'
import { confirmBaseBomImport, previewBaseBomImport } from '../baseBom'

vi.mock('../request', () => ({ default: { post: vi.fn() } }))

beforeEach(() => vi.mocked(request.post).mockReset())

describe('BOM Excel import API', () => {
  it('uploads the selected workbook for preview without changing database records', async () => {
    const file = new File(['workbook'], 'bom.xlsx')
    const preview = { rowCount: 2, rows: [], errors: [] }
    vi.mocked(request.post).mockResolvedValue(preview)

    await expect(previewBaseBomImport(file)).resolves.toEqual(preview)
    const [url, body, config] = vi.mocked(request.post).mock.calls[0]
    expect(url).toBe('/admin/base-bom/import/preview')
    expect(body).toBeInstanceOf(FormData)
    expect((body as FormData).get('file')).toBe(file)
    expect(config?.headers).toEqual({ 'Content-Type': 'multipart/form-data' })
  })

  it('uploads the same workbook to the atomic confirm endpoint', async () => {
    const file = new File(['workbook'], 'bom.xlsx')
    vi.mocked(request.post).mockResolvedValue(3)

    await expect(confirmBaseBomImport(file)).resolves.toBe(3)
    const [url, body] = vi.mocked(request.post).mock.calls[0]
    expect(url).toBe('/admin/base-bom/import/confirm')
    expect((body as FormData).get('file')).toBe(file)
  })
})

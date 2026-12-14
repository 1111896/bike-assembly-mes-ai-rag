import { describe, expect, it, vi } from 'vitest'
import request from '../request'
import { getMesGraph } from '../mesGraph'

vi.mock('../request', () => ({ default: { get: vi.fn() } }))

describe('MES relationship graph API', () => {
  it.each([
    ['BOM', 21, '/admin/graph/bom/21'],
    ['ROUTE', 32, '/admin/graph/route/32'],
    ['WORK_ORDER', 43, '/admin/graph/work-order/43']
  ] as const)('queries %s through its read-only business endpoint', async (kind, id, path) => {
    const result = { status: 'READY', message: 'ok', nodes: [], edges: [] }
    vi.mocked(request.get).mockResolvedValue(result)

    await expect(getMesGraph(kind, id)).resolves.toEqual(result)
    expect(request.get).toHaveBeenCalledWith(path)
    vi.mocked(request.get).mockClear()
  })
})

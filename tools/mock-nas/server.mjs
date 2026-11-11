// 本地 WebDAV mock：给模拟器上的两清当"假 NAS"，用于端到端验证同步引擎与实况探针。
// 数据全在内存里虚拟出来，磁盘上不落一个文件；地址、账号、密码都是假的。
//
//   node tools/mock-nas/server.mjs [port]
//
// 模拟器侧填：WebDAV 地址 http://10.0.2.2:8643 、账号 lqtest / lqtest 、共享名 lqshare 、
// 备份范围 Backup/Albums 、隔离区位置 QA 。
// 目录里刻意混着：MVIMG_*（命名直接认出）、大 jpg 尾部有 MP4/XMP（探针应判"是"）、
// 大 jpg 尾部干净（判"不是"）、小于 1MB 的 jpg 与 png（不配拉尾部）、录屏命名的 mp4、
// 一个中文子目录（验证逐级 PROPFIND 的路径编码）。
//
// 支持的动词：OPTIONS / PROPFIND(Depth:1) / GET(Range) / MKCOL / MOVE / DELETE。
// 内容模型：每个"文件"只有 size 和一段尾部字节，GET 时按区间现算，所以 3MB 的文件也不占内存。

import http from 'node:http'

const PORT = Number(process.argv[2] || 8642)
const USER = 'lqtest'
const PASS = 'lqtest'
const EXPECTED_AUTH = 'Basic ' + Buffer.from(`${USER}:${PASS}`).toString('base64')

const MP4_TAIL = Buffer.concat([
  Buffer.alloc(256, 0xff),
  Buffer.from('ftypisom', 'latin1'),
  Buffer.alloc(64, 0x20)
])
const XMP_TAIL = Buffer.concat([
  Buffer.alloc(128, 0x00),
  Buffer.from('<x:xmpmeta xmlns:x="adobe:ns:meta/"> MicroVideo 87132 </x:xmpmeta>', 'utf8')
])
const PLAIN_TAIL = Buffer.concat([
  Buffer.from([0xff, 0xd8]),
  Buffer.alloc(512, 0x42),
  Buffer.from([0xff, 0xd9])
])

/** path -> {dir:true, mtime} 或 {size, tail, mtime} */
const tree = new Map()
const dirs = []

function putDir(path, mtimeOffsetDays = 0) {
  tree.set(path, { dir: true, mtime: Date.UTC(2026, 9, 5 - mtimeOffsetDays, 6, 0, 0) })
  dirs.push(path)
}

function putFile(path, sizeBytes, tail, mtimeOffsetDays = 0) {
  tree.set(path, { size: sizeBytes, tail, mtime: Date.UTC(2026, 9, 5 - mtimeOffsetDays, 3, 0, 0) })
}

function build() {
  putDir('/')
  putDir('/lqshare')
  putDir('/lqshare/Backup')
  putDir('/lqshare/Backup/Albums')
  putDir('/lqshare/Backup/Albums/相机')
  putDir('/lqshare/Backup/Albums/Camera')
  putDir('/lqshare/QA')

  const MB = 1024 * 1024
  // 中文目录里的条目：验证扫描器逐级 PROPFIND 时的路径编码
  for (let i = 0; i < 6; i++) {
    putFile(`/lqshare/Backup/Albums/相机/微信图片_2026090${i}_12000${i}.jpg`, 2.4 * MB | 0, i % 2 ? MP4_TAIL : PLAIN_TAIL, i)
  }
  // 命名规则直接认出的一批（不该进探针名额）
  for (let i = 0; i < 40; i++) {
    putFile(`/lqshare/Backup/Albums/MVIMG_202609${String(10 + (i % 20)).padStart(2, '0')}_${String(100000 + i * 7).padStart(6, '0')}.jpg`,
      3.2 * MB | 0, MP4_TAIL, i % 9)
  }
  for (let i = 0; i < 4; i++) {
    putFile(`/lqshare/QA/ScreenRecording_09-${String(20 + i)}-2026-01-01-10-30-00.mp4`, 8 * MB | 0, MP4_TAIL, i)
  }
  // 探针该判成"是"的：名字普通，尾部真有 MP4
  for (let i = 0; i < 60; i++) {
    const tail = i % 3 === 0 ? XMP_TAIL : MP4_TAIL
    putFile(`/lqshare/Backup/Albums/IMG_202609${String(1 + (i % 28)).padStart(2, '0')}_${String(200000 + i * 13).padStart(6, '0')}.jpg`,
      2.6 * MB | 0, tail, i % 11)
  }
  // 探针该判成"不是"的：够大的普通静态 jpg
  for (let i = 0; i < 80; i++) {
    putFile(`/lqshare/Backup/Albums/PXL_202609${String(1 + (i % 28)).padStart(2, '0')}_0${String(300000 + i * 11).padStart(6, '0')}.jpg`,
      1.8 * MB | 0, PLAIN_TAIL, i % 13)
  }
  // 不该拉尾部的：太小 / 不是静态图
  for (let i = 0; i < 20; i++) {
    putFile(`/lqshare/Backup/Albums/thumbnail_${String(i).padStart(3, '0')}.jpg`, 300 * 1024, PLAIN_TAIL, i % 5)
  }
  for (let i = 0; i < 10; i++) {
    putFile(`/lqshare/Backup/Albums/scan_${String(i).padStart(2, '0')}.png`, 2.2 * MB | 0, PLAIN_TAIL, i)
  }
  // 子目录里也要有东西：扫描器会递归，顺便验证 Depth:1 逐级列举
  for (let i = 0; i < 12; i++) {
    putFile(`/lqshare/Backup/Albums/Camera/VID_2026090${i % 9}_0${String(400000 + i * 17).padStart(6, '0')}.mp4`, 12 * MB | 0, MP4_TAIL, i)
  }
}
build()

function childrenOf(dirPath) {
  const prefix = dirPath === '/' ? '/' : dirPath + '/'
  const out = []
  for (const path of tree.keys()) {
    if (path === dirPath) continue
    if (!path.startsWith(prefix)) continue
    const rest = path.slice(prefix.length)
    if (rest.length === 0 || rest.includes('/')) continue
    out.push(path)
  }
  return out.sort()
}

const encodeHref = (p) => p.split('/').map(seg => encodeURIComponent(seg)).join('/')

function httpDate(mtime) {
  return new Date(mtime).toUTCString().replace('GMT', 'GMT')
}

function propfind(path) {
  const entry = tree.get(path)
  if (!entry) return null
  const listed = [path, ...childrenOf(path)]
  const body = listed.map((p) => {
    const node = tree.get(p)
    const href = encodeHref(p === '/' ? '/' : p + (node.dir ? '/' : ''))
    const type = node.dir
      ? '<D:resourcetype><D:collection/></D:resourcetype>'
      : '<D:resourcetype/>'
    const size = node.dir ? '' : `<D:getcontentlength>${node.size}</D:getcontentlength>`
    return `<D:response><D:href>${href}</D:href><D:propstat><D:prop>${type}${size}` +
      `<D:getdisplayname>${p.split('/').pop()}</D:getdisplayname>` +
      `<D:getlastmodified>${httpDate(node.mtime)}</D:getlastmodified>` +
      `</D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>`
  }).join('')
  return `<?xml version="1.0" encoding="utf-8"?><D:multistatus xmlns:D="DAV:">${body}</D:multistatus>`
}

function virtualByte(node, offset) {
  if (!node.tail) return 0
  const tailAt = node.size - node.tail.length
  return offset >= tailAt ? node.tail[offset - tailAt] : 0
}

function readRange(node, from, to) {
  const buf = Buffer.alloc(to - from + 1)
  for (let i = 0; i < buf.length; i++) buf[i] = virtualByte(node, from + i)
  return buf
}

const send = (res, code, headers, body) => {
  res.writeHead(code, headers)
  res.end(body)
}

// ── 请求计数（r377 差量扫描验收用）：/__reset 清零，/__requests 看逐条日志与汇总 ──
const requestLog = []
const bump = (method, path) => {
  requestLog.push({ method, path, at: new Date().toISOString() })
}
const summarize = () => {
  const byMethod = {}
  const propfindPaths = []
  for (const r of requestLog) {
    byMethod[r.method] = (byMethod[r.method] || 0) + 1
    if (r.method === 'PROPFIND') propfindPaths.push(r.path)
  }
  return { total: requestLog.length, byMethod, propfindPaths }
}

const server = http.createServer((req, res) => {
  let path = decodeURIComponent(new URL(req.url, 'http://x').pathname)
  if (path.length > 1 && path.endsWith('/')) path = path.slice(0, -1)
  const base = { Server: 'Mock-LiangQing-WebDAV/1.0', DAV: '1, 2', 'Content-Type': 'text/plain; charset=utf-8' }

  if (req.headers.authorization !== EXPECTED_AUTH) {
    return send(res, 401, { ...base, 'WWW-Authenticate': 'Basic realm="mock-nas"' }, 'need auth')
  }
  // 管理端点（带鉴权，curl -u lqtest:lqtest）：不影响 WebDAV 语义
  if (path === '/__reset' && req.method === 'POST') {
    requestLog.length = 0
    return send(res, 200, base, 'reset')
  }
  if (path === '/__requests' && req.method === 'GET') {
    return send(res, 200, { ...base, 'Content-Type': 'application/json; charset=utf-8' },
      JSON.stringify(summarize(), null, 1))
  }
  bump(req.method, path)
  const node = tree.get(path)

  if (req.method === 'OPTIONS') {
    return send(res, 200, { ...base, Allow: 'OPTIONS, GET, HEAD, PROPFIND, MKCOL, MOVE, DELETE' })
  }

  if (req.method === 'PROPFIND') {
    const xml = propfind(path)
    if (!xml) return send(res, 404, base, 'not found')
    return send(res, 207, { ...base, 'Content-Type': 'application/xml; charset=utf-8' }, xml)
  }

  if (req.method === 'GET' || req.method === 'HEAD') {
    if (!node) return send(res, 404, base, 'not found')
    if (node.dir) return send(res, 200, { ...base, 'Content-Type': 'httpd/unix-directory' })
    const range = req.headers.range
    if (range) {
      const m = /bytes=(\d+)-(\d*)/.exec(range)
      if (!m) return send(res, 400, base, 'bad range')
      const from = Number(m[1])
      const to = m[2] === '' ? node.size - 1 : Math.min(Number(m[2]), node.size - 1)
      if (from > to || from >= node.size) {
        return send(res, 416, { ...base, 'Content-Range': `bytes */${node.size}` })
      }
      const body = readRange(node, from, to)
      return send(res, 206, {
        ...base, 'Content-Range': `bytes ${from}-${to}/${node.size}`,
        'Content-Length': body.length, 'Accept-Ranges': 'bytes'
      }, req.method === 'HEAD' ? undefined : body)
    }
    return send(res, 200, { ...base, 'Content-Length': node.size, 'Accept-Ranges': 'bytes' })
  }

  if (req.method === 'MKCOL') {
    if (node) return send(res, 405, base, 'exists')
    putDir(path)
    return send(res, 201, base)
  }

  if (req.method === 'DELETE') {
    if (!node) return send(res, 404, base, 'not found')
    tree.delete(path)
    return send(res, 204, base)
  }

  if (req.method === 'MOVE') {
    const destRaw = req.headers.destination
    if (!destRaw || !node) return send(res, 400, base, 'bad move')
    const dest = decodeURIComponent(new URL(destRaw).pathname)
    if (childrenOf(path).length > 0) return send(res, 409, base, 'dir not empty')
    tree.set(dest, node)
    tree.delete(path)
    return send(res, 201, base)
  }

  send(res, 405, { ...base, Allow: 'OPTIONS, GET, HEAD, PROPFIND, MKCOL, MOVE, DELETE' })
})

server.listen(PORT, '0.0.0.0', () => {
  const fileCount = [...tree.values()].filter(n => !n.dir).length
  console.log(`mock NAS on http://0.0.0.0:${PORT}  dirs=${dirs.length} files=${fileCount}`)
})

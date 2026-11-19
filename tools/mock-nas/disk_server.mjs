// 本地 WebDAV mock（**真供字节**版）：把磁盘上一个目录当作 NAS 根，供模拟器/真机上的两清连接。
//
//   node tools/mock-nas/disk_server.mjs <rootDir> [port]
//
// 与 server.mjs 的区别：那份是纯内存虚拟树、文件内容是现算的假字节（够验扫描与尾部探针，
// 但没法验「内容抽样」—— 假字节的摘要必然与手机上的真文件不同）。这份直接读磁盘上的真实文件，
// 所以「首尾抽样一致」这条分支才有真样本可对：把手机里的照片原样复制进 rootDir 即可。
//
// 支持的动词：OPTIONS / PROPFIND(Depth 0|1, 逐级递归由客户端自己走) / GET(Range) / HEAD /
// MKCOL / MOVE / DELETE。全部只在本目录内操作，不碰仓库其它文件。
//
// 管理端点（同样要 Basic 认证，curl -u lqtest:lqtest）：
//   POST /__reset     清零请求日志
//   GET  /__requests  逐条请求日志 + 按方法汇总（含 GET 是否带 Range、回的 200/206）
//
// ⚠️ 假凭据（lqtest/lqtest），只允许绑本机/模拟器回环，不要拿去连真 NAS。

import http from 'node:http'
import fs from 'node:fs'
import path from 'node:path'

const ROOT = path.resolve(process.argv[2] || '.lq-mock-nas')
const PORT = Number(process.argv[3] || 8645)
const USER = 'lqtest'
const PASS = 'lqtest'
const EXPECTED_AUTH = 'Basic ' + Buffer.from(`${USER}:${PASS}`).toString('base64')

if (!fs.existsSync(ROOT)) {
  console.error(`root 不存在：${ROOT}`)
  process.exit(2)
}

const log = []
const bump = (entry) => {
  log.push(entry)
  if (log.length > 5000) log.splice(0, log.length - 5000)
}

/** URL 路径 → 磁盘路径；越界（../）一律拒绝。 */
function resolve(urlPath) {
  const abs = path.resolve(ROOT, '.' + urlPath)
  const rel = path.relative(ROOT, abs)
  if (rel.startsWith('..') || path.isAbsolute(rel)) return null
  return abs
}

const encodeHref = (p) => p.split('/').map((seg) => encodeURIComponent(seg)).join('/')

function statOf(abs) {
  try {
    return fs.statSync(abs)
  } catch {
    return null
  }
}

function propfind(urlPath) {
  const abs = resolve(urlPath)
  if (!abs) return null
  const st = statOf(abs)
  if (!st) return null
  const self = { urlPath, abs, st }
  const items = [self]
  if (st.isDirectory()) {
    for (const name of fs.readdirSync(abs).sort()) {
      const childAbs = path.join(abs, name)
      const childSt = statOf(childAbs)
      if (!childSt) continue
      items.push({
        urlPath: urlPath === '/' ? `/${name}` : `${urlPath}/${name}`,
        abs: childAbs,
        st: childSt
      })
    }
  }
  const body = items.map(({ urlPath: p, st: s }) => {
    const isDir = s.isDirectory()
    const size = isDir ? '' : `<D:getcontentlength>${s.size}</D:getcontentlength>`
    const type = isDir
      ? '<D:resourcetype><D:collection/></D:resourcetype>'
      : '<D:resourcetype/>'
    const name = p.split('/').pop() || ''
    return `<D:response><D:href>${encodeHref(isDir && p !== '/' ? p + '/' : p)}</D:href>` +
      `<D:propstat><D:prop>${type}${size}` +
      `<D:getdisplayname>${name.replace(/&/g, '&amp;').replace(/</g, '&lt;')}</D:getdisplayname>` +
      `<D:getlastmodified>${new Date(s.mtimeMs).toUTCString()}</D:getlastmodified>` +
      `</D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>`
  }).join('')
  return `<?xml version="1.0" encoding="utf-8"?><D:multistatus xmlns:D="DAV:">${body}</D:multistatus>`
}

const base = {
  Server: 'Mock-LiangQing-WebDAV-disk/1.0',
  DAV: '1, 2',
  'Content-Type': 'text/plain; charset=utf-8'
}
const send = (res, code, headers, body) => {
  res.writeHead(code, headers)
  res.end(body)
}

const server = http.createServer((req, res) => {
  let urlPath = decodeURIComponent(new URL(req.url, 'http://x').pathname)
  if (urlPath.length > 1 && urlPath.endsWith('/')) urlPath = urlPath.slice(0, -1)

  if (req.headers.authorization !== EXPECTED_AUTH) {
    return send(res, 401, { ...base, 'WWW-Authenticate': 'Basic realm="mock-nas"' }, 'need auth')
  }
  if (urlPath === '/__reset' && req.method === 'POST') {
    log.length = 0
    return send(res, 200, base, 'reset')
  }
  if (urlPath === '/__requests' && req.method === 'GET') {
    const byMethod = {}
    for (const e of log) {
      const k = e.status ? `${e.method} ${e.status}` : e.method
      byMethod[k] = (byMethod[k] || 0) + 1
    }
    return send(res, 200, { ...base, 'Content-Type': 'application/json; charset=utf-8' },
      JSON.stringify({ total: log.length, byMethod, entries: log.slice(-80) }, null, 1))
  }

  const abs = resolve(urlPath)
  if (!abs) return send(res, 403, base, 'outside root')
  const st = statOf(abs)
  const entry = { method: req.method, path: urlPath, at: Date.now() }
  if (req.headers.range) entry.range = req.headers.range

  if (req.method === 'OPTIONS') {
    bump({ ...entry, status: 200 })
    return send(res, 200, { ...base, Allow: 'OPTIONS, GET, HEAD, PROPFIND, MKCOL, MOVE, DELETE' })
  }

  if (req.method === 'PROPFIND') {
    const xml = propfind(urlPath)
    bump({ ...entry, status: xml ? 207 : 404 })
    if (!xml) return send(res, 404, base, 'not found')
    return send(res, 207, { ...base, 'Content-Type': 'application/xml; charset=utf-8' }, xml)
  }

  if (req.method === 'GET' || req.method === 'HEAD') {
    if (!st) {
      bump({ ...entry, status: 404 })
      return send(res, 404, base, 'not found')
    }
    if (st.isDirectory()) {
      bump({ ...entry, status: 200 })
      return send(res, 200, { ...base, 'Content-Type': 'httpd/unix-directory' })
    }
    const mime = /\.png$/i.test(abs) ? 'image/png'
      : /\.mp4$/i.test(abs) ? 'video/mp4'
        : /\.jpe?g$/i.test(abs) ? 'image/jpeg' : 'application/octet-stream'
    const range = req.headers.range
    if (range) {
      const m = /bytes=(\d+)-(\d*)/.exec(range)
      if (!m) {
        bump({ ...entry, status: 400 })
        return send(res, 400, base, 'bad range')
      }
      const from = Number(m[1])
      const to = m[2] === '' ? st.size - 1 : Math.min(Number(m[2]), st.size - 1)
      if (from > to || from >= st.size) {
        bump({ ...entry, status: 416 })
        return send(res, 416, { ...base, 'Content-Range': `bytes */${st.size}` })
      }
      const length = to - from + 1
      bump({ ...entry, status: 206 })
      res.writeHead(206, {
        ...base,
        'Content-Type': mime,
        'Content-Range': `bytes ${from}-${to}/${st.size}`,
        'Content-Length': length,
        'Accept-Ranges': 'bytes'
      })
      if (req.method === 'HEAD') return res.end()
      return fs.createReadStream(abs, { start: from, end: to }).pipe(res)
    }
    bump({ ...entry, status: 200 })
    res.writeHead(200, {
      ...base, 'Content-Type': mime, 'Content-Length': st.size, 'Accept-Ranges': 'bytes'
    })
    if (req.method === 'HEAD') return res.end()
    return fs.createReadStream(abs).pipe(res)
  }

  if (req.method === 'MKCOL') {
    if (st) {
      bump({ ...entry, status: 405 })
      return send(res, 405, base, 'exists')
    }
    fs.mkdirSync(abs, { recursive: true })
    bump({ ...entry, status: 201 })
    return send(res, 201, base)
  }

  if (req.method === 'DELETE') {
    if (!st) {
      bump({ ...entry, status: 404 })
      return send(res, 404, base, 'not found')
    }
    fs.rmSync(abs, { recursive: true, force: true })
    bump({ ...entry, status: 204 })
    return send(res, 204, base)
  }

  if (req.method === 'MOVE') {
    const destRaw = req.headers.destination
    if (!destRaw || !st) {
      bump({ ...entry, status: 400 })
      return send(res, 400, base, 'bad move')
    }
    const destPath = decodeURIComponent(new URL(destRaw).pathname)
    const destAbs = resolve(destPath)
    if (!destAbs) {
      bump({ ...entry, status: 403 })
      return send(res, 403, base, 'outside root')
    }
    fs.mkdirSync(path.dirname(destAbs), { recursive: true })
    fs.renameSync(abs, destAbs)
    bump({ ...entry, status: 201 })
    return send(res, 201, base)
  }

  bump({ ...entry, status: 405 })
  send(res, 405, { ...base, Allow: 'OPTIONS, GET, HEAD, PROPFIND, MKCOL, MOVE, DELETE' })
})

server.listen(PORT, '0.0.0.0', () => {
  console.log(`mock NAS(disk) on http://0.0.0.0:${PORT}  root=${ROOT}`)
})

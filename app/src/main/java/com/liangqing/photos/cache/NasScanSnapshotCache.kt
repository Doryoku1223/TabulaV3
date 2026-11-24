package com.liangqing.photos.cache

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import com.liangqing.photos.nas.DirSnapshot
import com.liangqing.photos.nas.DirSnapshots
import com.liangqing.photos.nas.NasItem
import com.liangqing.photos.nas.NasPath

/**
 * 目录级快照的持久化（B′ 增量扫描，spec 103）。
 *
 * 复用 `liangqing-nas-cache.db`：这同样是**可丢弃**数据，结构变了就重建，
 * 绝不因为快照坏了让 App 打不开 —— 与积压缓存同一个生命周期、同一套失效规则，不另起一个库。
 *
 * 两张表而不是把文件塞成一行 JSON：目录即使一个文件都没有也要能被剪（相册目录本身通常不放文件，
 * 照片都在月份子目录里），所以"目录存在"这件事必须自己成行。
 */
@Entity(
    tableName = "nas_dir_snapshot",
    // 主键必须是 (作用域, 目录) 两个字段：只拿 scopeKey 当主键时，同一台 NAS 下的多个目录
    // 会互相覆盖，读回来只剩一个 —— 单测「快照写进去读回来一模一样」就是在这里抓到的。
    primaryKeys = ["scopeKey", "dirPath"]
)
data class DirSnapshotRow(
    val scopeKey: String,
    val dirPath: String,
    val mtimeMillis: Long
)

@Entity(
    tableName = "nas_dir_snapshot_file",
    indices = [Index("scopeKey", "dirPath")]
)
data class DirSnapshotFileRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scopeKey: String,
    val dirPath: String,
    val path: String,
    val displayName: String,
    val sizeBytes: Long?,
    val lastModified: String?
)

@Dao
interface NasScanSnapshotDao {

    @Query("SELECT * FROM nas_dir_snapshot WHERE scopeKey = :scopeKey")
    suspend fun dirs(scopeKey: String): List<DirSnapshotRow>

    @Query("SELECT * FROM nas_dir_snapshot_file WHERE scopeKey = :scopeKey")
    suspend fun files(scopeKey: String): List<DirSnapshotFileRow>

    @Query("DELETE FROM nas_dir_snapshot WHERE scopeKey = :scopeKey")
    suspend fun clearDirs(scopeKey: String)

    @Query("DELETE FROM nas_dir_snapshot_file WHERE scopeKey = :scopeKey")
    suspend fun clearFiles(scopeKey: String)

    /**
     * r267：换 NAS 地址 / 共享名 / 备份根后，旧 scopeKey 的快照再没有任何出口会清它，
     * 一轮约 3 万行会永久留在库里。save 时只保留当前作用域。
     */
    @Query("DELETE FROM nas_dir_snapshot WHERE scopeKey != :scopeKey")
    suspend fun clearOrphanDirs(scopeKey: String)

    @Query("DELETE FROM nas_dir_snapshot_file WHERE scopeKey != :scopeKey")
    suspend fun clearOrphanFiles(scopeKey: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDirs(rows: List<DirSnapshotRow>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFiles(rows: List<DirSnapshotFileRow>)

    /**
     * r487：文件已从 NAS 原路径移走（隔离 MOVE 成功 / 用户在 NAS 上自行删除）后，
     * 快照里的旧行必须删掉。否则 ScanPruning 继续按 mtime 剪掉该目录，下一轮扫描
     * 仍用旧文件列表 ⇒ 清单里永远留着「缩略图 404、隔离也 404」的幽灵条目。
     */
    @Query("DELETE FROM nas_dir_snapshot_file WHERE scopeKey = :scopeKey AND path IN (:paths)")
    suspend fun deleteFilesByPaths(scopeKey: String, paths: List<String>)

    /** r487：mtime 置 0 ⇒ 下轮 ScanPruning 必定不剪，强制重新 PROPFIND 该目录。 */
    @Query("UPDATE nas_dir_snapshot SET mtimeMillis = 0 WHERE scopeKey = :scopeKey AND dirPath IN (:dirs)")
    suspend fun invalidateDirs(scopeKey: String, dirs: List<String>)
}

/**
 * 读写快照。写入是**整份替换**：一轮扫描产出的就是完整的一套目录状态，
 * 增量合并会让"这轮已经不存在的目录"的快照永远留着，下轮就会被误剪。
 */
class NasScanSnapshotRepository(private val dao: NasScanSnapshotDao) {

    suspend fun load(scopeKey: String): DirSnapshots {
        val dirs = dao.dirs(scopeKey)
        if (dirs.isEmpty()) return emptyMap()
        val byDir = dao.files(scopeKey).groupBy { it.dirPath }
        return dirs.associate { row ->
            NasPath.of(row.dirPath) to DirSnapshot(
                mtimeMillis = row.mtimeMillis,
                entries = (byDir[row.dirPath] ?: emptyList()).map {
                    NasItem(
                        path = NasPath.of(it.path),
                        displayName = it.displayName,
                        sizeBytes = it.sizeBytes,
                        isCollection = false,
                        lastModified = it.lastModified
                    )
                }
            )
        }
    }

    /**
     * @return 是否真的写了库。一轮扫描若目录状态与上次完全一致，就没必要把约 3 万行
     *   delete 再 insert 一遍；只做两次 SELECT 比对即可（读比写便宜得多）。
     *
     * 比较前把文件行按路径排好：DB 没有 ORDER BY，读回来的顺序不稳定，
     * 不排序会让"内容其实一样"永远判成不等，优化形同虚设。
     */
    @Transaction
    suspend fun save(scopeKey: String, snapshots: DirSnapshots): Boolean {
        // r267：换了 NAS / 共享名 / 备份根，旧 scopeKey 的行再没人清。放在最前面，
        // 连「内容相同直接跳过写」那一支也能顺带把孤儿收掉。
        dao.clearOrphanDirs(scopeKey)
        dao.clearOrphanFiles(scopeKey)
        if (load(scopeKey).normalized() == snapshots.normalized()) return false

        dao.clearDirs(scopeKey)
        dao.clearFiles(scopeKey)
        if (snapshots.isEmpty()) return true
        dao.insertDirs(
            snapshots.map { (path, snapshot) ->
                DirSnapshotRow(scopeKey, path.value, snapshot.mtimeMillis)
            }
        )
        dao.insertFiles(
            snapshots.flatMap { (path, snapshot) ->
                snapshot.entries.map {
                    DirSnapshotFileRow(
                        scopeKey = scopeKey,
                        dirPath = path.value,
                        path = it.path.value,
                        displayName = it.displayName,
                        sizeBytes = it.sizeBytes,
                        lastModified = it.lastModified
                    )
                }
            }
        )
        return true
    }

    private fun DirSnapshots.normalized(): DirSnapshots =
        mapValues { (_, snapshot) -> snapshot.copy(entries = snapshot.entries.sortedBy { it.path.value }) }

    @Transaction
    suspend fun clear(scopeKey: String) {
        dao.clearDirs(scopeKey)
        dao.clearFiles(scopeKey)
    }

    /**
     * r487：把已移走的文件从快照摘掉，并让它所在的目录下一轮强制重列。
     * 只动本地快照表，NAS 上一个字节都不碰。
     *
     * @return 实际处理的路径数（供日志/单测核对）。
     */
    @Transaction
    /**
     * 作废这几个路径对应的目录快照。
     *
     * r780（真机实测定案）：**必须把祖先链一起作废**。扫描剪枝是自顶向下的 ——
     * 父目录 mtime 没变就被整棵剪掉（回放旧快照），这时再去失效里面的子目录等于没失效，
     * 因为那一层根本不会被走到。实测证据：还原一个文件后下拉重扫
     * `visited=1 pruned=318`、探针 `inNas=0` —— 文件明明在磁盘上（Depth:0 查得到），
     * 扫描却看不见，于是「刷新就没了」。
     *
     * @param roots 失效的**边界**（配置的备份根 / 隔离区根）。命中最长的那个就停，避免一路清到 `/`
     *              把整棵树都变成重扫。传空 = 老行为（只失效直接父目录）。
     */
    suspend fun invalidatePaths(
        scopeKey: String,
        paths: Set<String>,
        roots: Collection<String> = emptyList()
    ): Int {
        if (paths.isEmpty()) return 0
        val list = paths.filter { it.isNotBlank() }.toList()
        if (list.isEmpty()) return 0
        val boundaries = roots.map { it.trimEnd('/') }.filter { it.isNotEmpty() }
            .sortedByDescending { it.length }
        val dirs = LinkedHashSet<String>()
        for (path in list) {
            var dir = path.substringBeforeLast('/', "")
            var levels = 0
            val maxLevels = if (boundaries.isEmpty()) 1 else 64
            while (dir.isNotEmpty() && dir != "/" && levels < maxLevels) {
                dirs += dir
                levels++
                if (boundaries.any { it == dir }) break
                dir = dir.substringBeforeLast('/', "")
            }
        }
        dao.deleteFilesByPaths(scopeKey, list)
        if (dirs.isNotEmpty()) dao.invalidateDirs(scopeKey, dirs.toList())
        return list.size
    }
}

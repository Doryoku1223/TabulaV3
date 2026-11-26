# 两清 (LiangQing)

> **衍生作品声明**（遵循上游自定义协议第 2 条）
>
> - 原项目名称：**Tabula V3**
> - 原项目地址：**https://github.com/Doryoku1223/TabulaV3**
> - 原作者：**Tabula V3 开发团队**
> - 本仓库在其基础上新增**手机与 NAS 之间的双向删除同步**；`LICENSE` 文件原样保留。
> - **仅供个人 / 家庭使用，不作任何商业用途**，不含广告与任何变现手段。
>
> **与上游的隐私差异（重要）**：上游承诺"完全不联网"。两清为了同步删除**必须联网**，
> 但范围受限：只传文件名/大小/修改时间等**元数据**，**不上传任何照片或视频内容**，
> 只连接**你自己局域网内的 NAS**，无遥测、不收集行为数据，NAS 凭证只存本机。
>
> 设计文档见 [`docs/superpowers/specs/`](docs/superpowers/specs/)。

**开发与交接文档导航**

| 想知道 | 看 |
|---|---|
| **还剩什么没做** | [`docs/TODO.md`](docs/TODO.md) —— 待办唯一入口（P0/P1/P2 + 已完成 + 已否决） |
| 现在是什么状态、每一轮改了什么 | [`docs/HANDOFF.md`](docs/HANDOFF.md) |
| 多语言进度与坑 | [`docs/I18N-PLAN.md`](docs/I18N-PLAN.md) |
| 液态玻璃的验收清单 | [`docs/GLASS-EDGE-CHECKLIST.md`](docs/GLASS-EDGE-CHECKLIST.md) |
| 历史证据（缺陷复现、审查、原型） | [`docs/archive/`](docs/archive/) —— **已结案，不要当现状读** |

---

<p align="center">
  <img src="app\src\main\res\mipmap-xxxhdpi\ic_launcher.webp" width="120" alt="Tabula Logo">
</p>

<h1 align="center">Tabula V3 | 重拾 · 秩序</h1>

<p align="center">
  <strong>相册整理工具 / Minimalist Photo Cleaner</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-green?style=flat-square" alt="Platform">
  <img src="https://img.shields.io/badge/Version-3.3.3-blue?style=flat-square" alt="Version">
  <img src="https://img.shields.io/badge/API-34%2B-orange?style=flat-square" alt="Min SDK">
</p>

<p align="center">
  Tabula 帮你重新发现与整理你的回忆。<br>
  没有繁杂的干扰，只有纯粹的整理体验与极致的指尖触感。
</p>

<div align="center">

### :inbox_tray: [点击下载最新 APK (Download V3 .apk)](https://github.com/Doryoku1223/TabulaV3/releases/latest)

</div>

---

## 软件简介 (Introduction)

相册里照片越来越多，想要整理却无从下手？每次打开相册都感到焦虑和混乱？

**Tabula V3** 正是为解决这个问题而生。它采用独特的卡片式交互设计，让整理照片变得像刷短视频一样简单有趣。左右滑动保留喜欢的照片，上滑删除不需要的，下滑归类到自定义图集——一切操作都可以单手完成，利用碎片时间就能轻松搞定相册整理。

项目名 **Tabula** 源自拉丁语"Tabula Rasa"（白板），寓意着重新开始、回归纯净。就像给你的相册重新梳理一遍，让回忆更加清晰有序。

这是一款完全免费、100% 本地处理的相册整理工具，没有广告，不联网，不上传任何数据。所有代码开源，欢迎个人学习使用。开发 Tabula 的初衷很简单：让每个人都能轻松管理自己的照片回忆，重拾生活的秩序感。

---

## 功能介绍 (Features)

* **卡片式整理**：Tinder 风格的卡片交互，左右滑动保留、上滑删除、下滑归类，单手即可轻松操作
* **批次管理**：每次推送 5/10/15/20/30 张照片，利用碎片时间轻松整理，拒绝焦虑
* **智能回收站**：删除照片先进入本地回收站，支持批量恢复，给你后悔的机会
* **自定义图集**：创建专属图集，自定义名称，可以拖拽排序
* **同步系统相册**：一键将图集同步到系统相册
* **专清模式**：支持图集专清跟月份专清，两种模式
* **随机漫步**：真正随机抽取照片，带冷却期机制避免重复
* **相似推荐**：基于时间、尺寸、大小等特征，优先推荐相似照片帮你清理连拍
* **100% 本地处理**：所有数据存储在本地，绝不上传任何照片，隐私彻底保障

---

## 赞助与支持 (Support)

> *如果 Tabula 对你有所帮助，欢迎请作者喝杯咖啡 ☕*

<table align="center" style="border:none;">
  <tr>
    <td align="center" width="50%">
      <img src="app\src\main\res\drawable\qr_wechat.jpg" width="200" alt="微信收款码">
      <br>
      <b>微信支付</b>
    </td>
    <td align="center" width="50%">
      <img src="app\src\main\res\drawable\qr_alipay.jpg" width="200" alt="支付宝收款码">
      <br>
      <b>支付宝</b>
    </td>
  </tr>
</table>

### 🌟 感谢支持者

感谢以下朋友的支持（不按时间排序）：

[@Summer_233](https://github.com/tanbq-code) | @WIdei | @柴郡 | @k | @辰小筱 | @Orion | @**豪 | @**藩

---

## 加入我们 (Join Us)

如果您在使用过程中遇到 Bug，或对 Tabula V3 有新的功能建议，欢迎通过以下方式联系：

📧 邮箱：2922147939@qq.com

💬 QQ 交流群：1082340405


---

## 开源协议 (License)

本项目采用自定义开源协议，具体条款如下：

✅ **允许：**
- 个人学习和研究使用
- Fork 和查看源代码
- 提出问题和改进建议

⚠️ **限制：**
- 二次创作和修改版本必须在显著位置标明原项目来源
- 禁止将本项目或其二次创作用于任何商业用途
- 禁止对本项目的修改版本进行收费或盈利行为

如需商业合作，请通过邮箱 2922147939@qq.com 联系作者。

---

## 🙏 致谢 (Acknowledgments)

感谢 [果核剥壳 - 互联网的净土](https://www.ghxi.com/) 对本项目的宣传


如有问题或建议，欢迎在 Issues 中提出，或在 Discussions 中参与讨论。

---

<p align="center"> 欢迎你的加入 </p>

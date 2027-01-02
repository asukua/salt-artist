# SPW 1.21.0 兼容

Salt Artist 0.3.8 按 Windows Steam 公开分支 build `27756248` 适配。`app/ffmpeg-x64.dll` 共 135,082,127 字节，SHA-256 `a091b9f0abcb58b4a12cd4d86c459024c6eb9ad77328989b05163b4063a3e9d3`。

- 目录页 U+022F、条目 U+0844、ViewModel U+01AA、Ready U+0725/U+0528、分组 U+0E99。仍通过 U+052A 观察 `StateFlow`，导航背景叠色从 U+06B7 读取。
- 头像首参、目录分组和 U+06C7 返回的完整艺人流都改用 `com.xuncorp.voxzen.data.\u052B`。仅更新类名会导致头像调用定位失败，目录和批量下载也无法直接读取 `getName()`。`NativeArtistRows` 在首次读取时校验 U+037F 的返回类型，取出原始 `Artist` 后再读取姓名、封面和收藏状态。旧版继续直接读取实体。
- 原生歌曲列表 U+0A28 和菜单 U+0236 仍接收原始 `Track`。歌曲桥保留 1.20.0 的菜单定位方式，按版本读取菜单配置与壁纸玻璃效果。

`scripts/verify-host.py` 在 1.21.0 通过 176 项检查，缓存的 Steam 1.19.1 归档通过 64 项。隔离 JVM 使用两版宿主定位器验证了艺人页、头像和目录调用点，并在 1.21.0 实例化了真实的艺人、包装对象、分组和 Ready 状态。另已核对主题、字体、导航过渡、原生歌曲分组、菜单展开与关闭，并用宿主 libmpv 连续绘制 3840×2160 动态头图。实际窗口中的菜单动作、播放、联网批量下载及其他发行渠道仍待实测。

# SPW 1.20.0 兼容

Salt Artist 0.3.7 按 Windows Steam 公开分支 build `27144218` 适配。`app/ffmpeg-x64.dll` 共 130,428,457 字节，SHA-256 `b84d89e497ad379bdb4649b789cf384ced44cd3253cc69815239150f388fd9ac`。宿主随 [1.20.0 EA](https://store.steampowered.com/news/app/3009140/view/716797536413681117) 升级到 Workshop API dev25、Compose Multiplatform 1.13.0 和 SaltUI 3.1.0。

- 艺人页、头像和目录的混淆类已重新定位。目录 screen U+0116、item U+03A3、ViewModel U+10B6、Ready U+0258/U+0528、分组 U+0455，仍从 U+052A getter 只读观察 `StateFlow`。备用网格定位签名包含新增的 `LazyLayoutCacheWindow` 参数。
- 批量下载读取 U+068D 的未筛选艺人流。目录配色和字体使用 1.20.0 保留名称的 SaltUI 类，导航背景叠色从 U+067A 读取。自定义明暗主题保留宿主的 indication。
- 全部歌曲页和预览行按各自的宿主版本选择原生组件。1.20.0 歌曲菜单使用 SaltUI 的指针定位锚点，原生歌单的壁纸玻璃上下文也纳入检查。播放器、曲库原始 `Track` 查询和导航仍使用通过复核的既有入口。

仍以已有的 Workshop API dev22 和 Compose Multiplatform 1.12.1 编译同一个安装包，兼顾 1.19 系列。1.20.0 的宿主归档保留插件所调用的旧 Compose JVM 签名。本轮通过更新宿主入口与桥接契约接入新增接口，编译依赖仍以最早支持版本为基准。

1.20.0 的字节码复核通过 169 项检查，缓存的 Steam 1.19.1 归档通过 64 项。真实宿主定位器在隔离 JVM 中核对了两个版本的艺人页、头像和目录调用点。新版归档还通过了目录明暗主题、字体、背景过渡、导航栈、原生歌曲分组及菜单状态的隔离验证。动态头图使用新版宿主的 libmpv 软件渲染，连续读取并绘制了 3840×2160 解码帧。实际窗口中的菜单动作、播放、窗口材质以及其他发行渠道仍待实测。

# 0.3.4 歌曲界面兼容

本轮在已核实的 1.19.3 profile（艺人目录 screen U+0998）启用原生歌曲列表和右键菜单桥；不根据混淆类仍然存在就向旧宿主或新版本扩展。入口、页面过渡和降级选择的原因见 [0.3.4 设计](artist-design.md#034-歌曲入口动画与原生歌曲交互)。0.3.3 的翻页和独立页历史记录继续保留。

全部歌曲页调用 `androidx.compose.ui.\u05EA.\u037F` 的 `TrackLazyColumn`，输入为 `\u06CB<\u03D3, Track>` 分组，使用 `\u03D3$\u0528` 无分组 key 和宿主默认状态、行配置、菜单选项；宿主列表内部已经处理右键。主页预览及插件降级行调用 `androidx.compose.ui.\u0E09.\u037F(\u05DC, Set<Track>, \u066F, Composer, int, int)`，默认选项掩码为 4；状态 `\u05DC(false)` 的 `\u0528()` 打开、`\u0529()` 关闭。菜单自身使用当前鼠标位置定位，不另建插件菜单遮盖原生弹出层。

原始 `Track` 复用添加时间读取所用的同一次 suspend raw query，并按 ID 保存，刷新和关闭时同步更新。原生列表还检查显示字段与插件 `ArtistTrack` 一致；字段覆盖导致不一致时保留插件表格，避免原生组件显示未经覆盖的值。进入任一原生 composable 前先核验反射签名、7 个 SaltTheme Local、Navigator、Clipboard、ViewModelStoreOwner 与 SavedStateRegistryOwner；不满足时使用插件表格和基础右键，不在原生 composable 已打开组合组后 catch 异常再拼接降级界面。独立歌曲页同步宿主主题，原生文字和页面背景使用一致的深浅色。

原生列表根据输入分组设置播放队列，`Function2<Composer, Integer, Unit>` 是空列表插槽，不是歌曲点击回调。非空搜索使用插件表格，避免搜索结果替代完整艺人播放队列。

已提取的当前宿主 class、菜单契约检查和桌面导航反汇编保存在 `build/reports/song-context-034/`。桌面导航使用刚度 500 的弹簧，具体进入／返回方向见设计记录；原生桌面菜单调用链未证实固定动画参数，因此不额外叠加插件动画。常规验证入口仍为 `test testHostRuntime plugin`，真实 Compose／Skia 场景使用 `verifyArtworkRuntime`，本轮运行报告目录为 `build/reports/artwork-034/`。上述入口和证据范围不代表已经完成实际宿主的菜单动作与主题切换验收。

# 0.3.1 验证增量

0.3.1 以原 0.3.0 源码和安装包作为功能基线，保留原有宿主映射、完整归档相同的兼容回退、字体和独立 CPU 动态头图路径。新增总列表主题与预下载接口由 `scripts/verify-host.py` 复核；安装包基线检查使用 `scripts/verify-baseline.py --settings-revision regional-biography`，仅允许用户指定的五个地区/语言旧设置替换为两个新设置，其余设置合同、原 100 个顶级功能类及 2 个字体资源继续保留。迁移约定见[统一地区与简介偏好](artist-design.md#031-统一地区与简介偏好)。

`test testHostRuntime plugin` 在完整 JDK 与宿主裁剪模块范围下验证 266 项测试。下载、缓存和首帧优化另用宿主运行时与 native 库在隔离进程验证；相关证据和实际测量范围见[设计记录](artist-design.md)。本轮优化了首帧交接并将完整视频加入批量下载，不能再认为这些实现与 0.3.0 完全相同；独立会话、CPU 帧所有权和离页释放约束保持不变。隔离验证不能替代宿主窗口中的最终交互验收。

# 宿主兼容与复核

0.2.2 使用宿主内置 libmpv 的公共 SW render API 输出 CPU 帧，相关 render context、property-change 事件及非阻塞事件读取已在本机 1.19.2 独立运行验证；仍不接宿主视频 Surface 或共享纹理。缺少该 API 的宿主保留截图后端，未知宿主版本仍受原版本登记限制。线程、缓冲所有权与性能证据见 [0.2.2 设计](artist-design.md#022-cpu-视频输出与紧凑目录)。

0.1.8 曾根据退出反馈暂停动态播放；0.1.9 改为独立 CPU 解码及普通 raster 图像绘制，恢复开关，完全移除宿主视频 Surface 调用。实现与验证边界见 [设计记录](artist-design.md#019-动态渲染替换)。

0.2.1 沿用 CPU 视频路径，分辨率、缓存与生命周期边界见 [设计记录](artist-design.md#021-列表接入修复与动态视频缓存)。列表使用 `З.Ϳ(ס, Composer, int, int)` 的唯一导航 afterComposable，以及 ViewModel `ס.Ԫ(): StateFlow` 的普通方法 Hook，在插件层只读收集原状态；状态与分组各验证唯一 List 字段。0.2.0 曾使用的 Success UI 调用在同类内出现两次，宿主定位器拒绝注册，不能继续用“方法存在”作为调用唯一的依据。`verify-host.py` 检查 getter 签名及导航调用次数，`scripts/DirectoryHookProbe.java` 另用真实宿主定位器在独立 JVM 验证两种注册目标，同时复现旧歧义，不在宿主中预加载转换目标。

## 兼容策略

`HookTargets.forHost()` 按版本选择已核实目标，支持 1.19.0 至 1.19.3、1.20.0、1.21.0 及其 `-` 后缀。未知版本从导航类资源定位宿主归档，不加载目标类。只有整个归档的 SHA-256 与已核实的 Steam 1.19.2、1.19.3、1.20.0 或 1.21.0 归档完全一致时才复用映射。读取失败或归档不匹配时保留原生页。已登记版本按版本映射，其他渠道仍需核查。

混淆名会随升级变化，旧类也可能仍然存在。1.19.1 中仍可找到 1.19.0 的旧艺人页和 ViewModel 名称，但它们已不对应艺人页，因此不使用“兼容整个 1.19.x”或“类存在即兼容”的判断。

| 目标 | 1.19.0 | 1.19.1 / 1.19.2 | 1.19.3 | 1.20.0 | 1.21.0 |
| --- | --- | --- | --- | --- | --- |
| 艺人页 | `androidx.compose.ui.ķ` / U+0137 | `androidx.compose.ui.θ` / U+03B8 | U+011A | U+021D | U+0B24 |
| ViewModel | `androidx.compose.ui.Ź` / U+0179 | `androidx.compose.ui.Ⴉ` / U+10A9 | U+0AA2 | U+1027 | U+0F00 |
| 头像 | `androidx.compose.ui.ș` / U+0219 | `androidx.compose.ui.ࡃ` / U+0843 | U+097E | U+025F | U+054C |
| 方法名 | `Ϳ` / U+037F | `Ϳ` / U+037F | U+037F | U+037F | U+037F |

导航调用者为 `com.xuncorp.voxzen.ui.navigation.ComposableSingletons$AppNavigation_desktopKt`。艺人页 JVM 描述符为 `(ScreenRoute$ArtistContent, 对应版ViewModel, Composer, int, int) -> void`。头像描述符为 `(艺人数据, Modifier, Composer, int, int) -> void`，其中 1.19 系列和 1.20.0 传 `Artist`，1.21.0 传上文的包装对象。Workshop 参数列表只传前两个业务参数。

## 界面与播放接入

0.2.6 的普通文本和输入框只继承宿主字体族，保留插件自己的字号、字重和颜色。0.3.0 的无图片艺术字艺人标题例外：优先使用系统中已安装的 SF Pro，否则使用随插件附带、采用 SIL OFL 1.1 的 Inter Display Bold 近似 Apple Music 的标题；这只改变标题，不改宿主字体设置，东亚等字形继续由系统回退。1.19.2 的 Salt UI `ContentStyle.kt` 将 `LocalTextStyle` 暴露为 `androidx.compose.ui.\u10C7.\u0528()`；AppTheme 按字体策略选出的 MiSans Regular 等字体由该 CompositionLocal 传递。桥接在首次组合时延迟解析，校验静态无参签名及 `CompositionLocal<TextStyle>` 类型；组合中读取当前值以跟随设置变化。普通文本桥接缺类或契约不符时回退系统字体，也不新增 Hook。图片艺术字保持原图。

0.2.6 的独立 Compose／Skia 场景曾确认普通文本、列表搜索、歌曲搜索、编辑框和当时的无艺术字标题均继承字体，运行中切换字体与系统回退也能同步；0.3.0 已按上文将标题改为独立字体。166 项既有测试及 `test plugin` 通过。本地证据在 `build/reports/font-026/`，宿主界面仍由用户验收。

主页面采用 `afterComposable` 整页覆盖，位于原生艺人内容之上、宿主迷你播放器之下。相同调用点的 `replaceComposable` 曾注册成功却从不组合插件内容；`afterComposable` 已有实际渲染证据，所以保留覆盖方案。更换方案前必须重新确认组合行为，不能仅看注册结果。

艺人页的原生圆头像只在该页作用域内隐藏，以避免入场动画时透出；主覆盖注册失败时关闭图片资源并返回，不单独隐藏原生头像。头像 Hook 失败仅降级，`stop()` 清理已注册句柄与后台资源。艺人列表头像与排序是独立接入，见 [列表扩展设计](artist-design.md#艺人总列表扩展)。

注册前不能用 `Class.forName` 预加载转换目标，`initialize=false` 也会加载类，可能错过首次转换。播放与导航反射维持延迟执行。dev23 的 `HookRegistrar` 无匹配次数或签名验证 API，`HookHandle` 只能证明注册成功。

播放使用 `PlaybackController.setPlaybackQueue`。点击专辑卡片导航到宿主 `AlbumContent`；卡片播放按钮仅播放，不触发导航。曾以插件聚合的显示名与截断艺人构造路由，导航后出现空白页。1.19.3 宿主字节码中，歌曲入口直接传 `Track.getAlbum()` 和 `Track.getAlbumArtist()`，专辑入口传 `Album.getTitle()` 和 `Album.getArtist()`；因此插件现使用原始曲目的完整专辑名和专辑艺人，保留空值，不使用插件自定义名称或截断艺人。该参数来源已根据字节码核实，宿主交互仍需实际验收。

## 播放命令顺序

1.19.3 的原生歌曲、艺人播放入口按顺序调用 `PlaybackController.setPlaybackQueue`、`prepare`、`play`。插件过去漏掉 `prepare`：上首正在播放时切换曲目可能只切歌而不出声。0.2.9 尝试在切歌后检查并补发播放，但实际日志显示检查超时，未解决问题；0.2.10 移除该补发，改用宿主原生的三步顺序，避免延迟重试干扰手动暂停。上述原生调用顺序已根据字节码核实；能否消除实际故障仍需宿主测试。

## 动态头图运行时约束

0.1.7 动态头图尝试通过延迟反射复用宿主 mediamp/mpv 播放器与 Compose surface，不把宿主播放器类或解码器打入插件。它使用独立、静音、循环的会话，不调用音乐播放队列；宿主缺类、ABI 不符、网络或解码失败时保留当前 poster。

会话必须在头图离开可播放范围、窗口失焦、切换艺人、关闭动画或停用插件后释放。当前实现将视频放入头图相同的渐隐和裁剪层，并等待真实帧就绪；这些约束需要独立的 runtime harness 和宿主交互分别验证。既有 Hook class 的字节码复核不覆盖新播放器桥，不能据此宣称所有已登记宿主均已完成动态头图运行验收。素材解析与缓存见 [设计记录](artist-design.md#当前-poster-与动态头图)。

## 权限与打包

编译期 Workshop Gradle 插件与 API 为 dev22，宿主 1.19.1 / 1.19.2 内 API 为 dev23；编译通过不能替代宿主联动验证。Kotlin、Compose 与 Workshop API 使用 `compileOnly`，由宿主提供运行时。

`.spmod` 必须在**插件根目录**的 `META-INF/MANIFEST.MF` 声明 `Plugin-Permissions: class-transform,library-read`。`classes/META-INF/` 不能替代根描述符。目录插件若用 `plugin.properties`，宿主 properties 描述符会丢弃自定义权限字段；授权仍由模组管理控制。

打包时将 Manifest 同时放入包根与 `classes/`，保持版本、权限一致，不打入 Kotlin、Compose、JUnit 或测试类。

## 1.19.1 字节码证据

- 配置 `app/Salt Player for Windows.cfg`：`-Djpackage.app-version=1.19.1`。
- classpath 归档为 `app/ffmpeg-x64.dll`（ZIP/JAR），110,981,532 字节，SHA256：`16100f0f90534b748366fa0974ac3eebb3c87de8e8cf29eb2685a96479e9becf`。
- 导航类 `lambda_778954608$lambda$0` 的位置 103 有唯一艺人页调用：`invokestatic #399` → `θ.Ϳ(ArtistContent, Ⴉ, Composer, int, int)`。
- 艺人页有一条头像调用（常量池 #560）；艺人列表类 `Ⴅ` 也调用同一头像（#149，位置 694），页内隐藏必须限定 `inClass = θ`。
- `PlaybackController.INSTANCE`、`setPlaybackQueue(List, int)` 和单项重载存在。
- `PiscesMediaItem` 的六个 String 构造参数、`AppNavigationKt.getLocalNavigator()`、`Navigator.back()` / `navigate(ScreenRoute)`、`ArtistContent(String)` / `getName()`、`AlbumContent(String, String)` 均存在。

## 1.19.2 字节码证据

- 配置 `app/Salt Player for Windows.cfg`：`-Djpackage.app-version=1.19.2`。
- classpath 归档 `app/ffmpeg-x64.dll` 为 110,975,334 字节，SHA256：`e616a7b0b297a5843695b4bfb5da9c1cc859a71682cc23674963a7b27b9032c1`。
- 复核脚本提取的导航调用者、艺人页、ViewModel、头像、列表项、播放控制器、媒体项与导航路由等 12 个 class 均与 1.19.1 字节完全一致，原有唯一调用点和播放、导航签名保持不变。
- 独立核对目录 screen `З` / U+0417、item `Ⴅ` / U+10A5 及其 renderer、ViewModel、状态、分组与 Compose grid/builder/interval/lambda，共 14 个 class 也与 1.19.1 字节完全一致。继续使用既有列表接入，不改排序或头像布局算法。
- 另核对实际使用的 14 个 Workshop API 类，其公开成员名称、描述符与静态标记均保持编译依赖 ABI。基础复核脚本不覆盖这些 API、目录内部结构或运行时回调派发，不能把脚本通过视为全功能运行验收。
- 原始曲库 Library 实现的唯一 `Function1` 访问器、Continuation 查询及 `Track.getId()` / `getAddedTime()` 保持不变，相关 8 个 class 与 1.19.1 字节一致。查询服务 `androidx.compose.ui.ۋ` 整类有变化，实际使用的查询方法仍直接委托同一 DAO；不据此认定整个服务未变。
- 0.1.6 显式登记 1.19.2，保留旧版映射；该结果不扩展到尚未核实的 1.19.3 或其他版本。

## 1.19.3 字节码与隔离验证

- 本机 Steam 归档为 111,314,231 字节，SHA-256 `75eb9f7185acbbb2302fbcf3356d70f08958a410d2eaf32443abedddafa0e9a0`。脚本核实主页面、播放导航签名及艺人列表调用。
- 列表 screen U+0998、item U+0769、ViewModel U+05E6、Ready U+0C36/U+0528、分组 U+06CB；StateFlow getter 仍为 U+052A。实际宿主定位器的隔离检查确认唯一导航调用和 getter 可定位，并复现旧 Success 调用歧义；Ready 和 Group 各有唯一 List 字段。
- 宿主字体桥在独立 JVM 中返回了 1.19.3 实际 LocalTextStyle；Workshop API dev22 的 37 个 class 的公开成员均存在。169 项自动测试及构建通过。上述结果不能替代安装后在宿主界面验证列表、播放、动态视频和字体。
- 未来版本只在整个归档字节一致时自动复用：旧混淆类残留、局部签名相同都不足以证明调用职责未变，整包变动时保留原生页并仅写日志。

## 0.4.7 液态玻璃验证

已在 Windows Steam 版 SPW 1.21.0 的隔离渲染场景中核对控件折射、头图下缘对比度、播放键点击与纯色模式切换。旧版不打包 SaltUI，也不预加载宿主转换目标。1.20.0 的玻璃效果尚未单独实测，按实际可用接口启用。绘制和回退逻辑见[艺人页设计](artist-design.md#047-艺人页液态玻璃)。

## 复核命令

设置 `JAVA_HOME` 为 JDK 25，按实际宿主修改路径和版本。第一条命令用 `javap` 核对归档，第二条在独立 JVM 中复现主题、导航和液态玻璃测试。

```powershell
$env:SPW_JAR = "C:\path\to\Salt Player for Windows\app\ffmpeg-x64.dll"
python scripts/verify-host.py --jar $env:SPW_JAR --java-home $env:JAVA_HOME --output build/reports/host-compatibility/1.21.0
.\gradlew.bat -I scripts/verify-host-tint.init.gradle -I scripts/verify-host-glass.init.gradle "-PhostArchive=$env:SPW_JAR" "-PhostVersion=1.21.0" verifyHostNavigationTint verifyHostLiquidGlass
```

输出包含 `evidence.json`、提取的 class 与反汇编；契约不满足时返回非零。新增版本仍需人工对照 `HookTargets` 并做宿主运行检查。提取的宿主 class 不随插件分发。

## 验证范围

0.1.7 的地区策略、交互式匹配、动态素材与播放 harness 仍在统一验证，当前没有本轮最终测试数量或宿主 UI 通过结论。0.1.6 曾通过 81 项自动测试及 `test plugin` 构建，包根与 `classes/` 的 Manifest 版本和权限一致；该历史结果覆盖逐版兼容映射、身份、语言缓存、配置、添加时间查询与真实 Compose interval builder，不能替代新增播放器桥的验证。

旧版 0.1.1/0.1.2 曾在 Steam 1.19.1 验证页面渲染、菜单、滚动、播放、返回及停用恢复；0.1.7 未操作宿主界面，1.19.2 的渲染与交互仍由用户手动验收。

列表增强依赖 Compose 内部契约，具体证据与守卫见 [设计记录](artist-design.md)。窗口缩放、深浅色、快速切艺人、缺图、大量曲目及不同宿主渠道仍需运行验证。Release 包与校验文件以 [Releases](https://github.com/asukua/salt-artist/releases) 为准。

## 历史渲染修正

以下约束保留为后续维护依据：

- 下缘取色曾因正亮度偏移与逐通道截顶变成灰色，现使用统一亮度缩放保留色相；次要文字提高到 0.70 不透明度。
- `fillMaxSize().width(96.dp)` 会被前者约束为整页宽，左缘遮罩必须限制真实宽度并放在照片层，避免压暗文字。
- 顶栏折叠参数需要 0～1 进度，不能直接传滚动像素。
- 模糊层也必须在底缘淡出，否则会覆盖清晰层的淡出并重新产生硬边。

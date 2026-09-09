# 雾光纸笺：新增壁纸资产

生成日期：2026-09-09。工具：内置 image_gen。无外部参考图片、无人像、无文字。
每幅图为 1024 × 1536 的原始 PNG，直接纳入 `app/src/main/res/drawable-nodpi/`。

| 资源 | 图库名称 | 原始生成文件 |
| --- | --- | --- |
| wallpaper_mist_lake.png | 雾起时 | exec-43564a25-d216-4775-b36d-18d09743400f.png |
| wallpaper_glass_garden.png | 光的花房 | exec-a9bcbbc9-8a3c-42f4-9baf-7a739bbcd6df.png |
| wallpaper_lavender_tide.png | 晚潮 | exec-c0afd8ed-6492-42ba-b08f-153bab169b02.png |
| wallpaper_moonlit_shore.png | 月亮来信 | exec-42c85eef-f64c-4e32-b829-3a88fe716810.png |

原始生成文件另存于本地生成记录；发布用原图见 `app/src/main/res/drawable-nodpi/` 中对应资源。

## 共用提示词

Use case: illustration-story. Asset type: full-bleed portrait Android wallpaper for a private journaling and companion app called Wujian. Generate one finished portrait image, about 1024x1536. Contemporary watercolor on very fine pearl-white paper, delicate pigment granulation, airy mist, understated and sophisticated, no vintage yellow cast. Gentle low contrast, luminous pale mist blue, pearl white and subtle lavender. A lyrical natural scene with generous calm negative space across the central upper two thirds for legible UI overlays; details mostly near the lower third and edges. No text, typography, interface, logos, watermarks, borders, collage or people.

每次在共用提示词后追加对应场景：

### 雾起时

A quiet lake at dawn. Very distant blue-lavender mountains dissolve in fog. A few slender reeds and small white wildflowers near the lower foreground. The lake softly reflects the pearl sky. Pale rose horizon, clean blue air, tranquil spacious composition.

### 光的花房

A sunlit conservatory opening onto a meadow. Delicate sage-green stems, translucent pale leaves and tiny white blossoms frame the lower corners; a distant open glass arch is barely suggested to one edge. Pale blue sky and diffuse white daylight fill most of the center. Intimate botanical watercolor.

### 晚潮

A lavender shoreline at dusk. Soft pearl-pink clouds, pale violet sea, distant hazy islands. Small sea grasses sway at the lower edge and a narrow path curves towards water. Luminous early evening with no harsh sunset orange, extremely subtle reflected light and spacious sky.

### 月亮来信

A peaceful moonlit shore rendered in soft watercolor. Desaturated periwinkle and dusty blue, translucent silvery mist over the sea, one small luminous crescent moon high in the sky, a few restrained stars. Subtle lavender flowers at the bottom edge. Dreamlike quiet, soft dusk-blue values rather than pitch black, expansive calm center.

## 使用范围

四幅新图加上八幅原有资源形成 12 项画廊。自动模式随清晨、白日、黄昏与深夜选择新图。全局、单会话和桌面小组件可以分别选择，支持用户照片及随完整备份恢复。

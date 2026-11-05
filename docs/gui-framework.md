# Внутренний GUI-фреймворк Biomorphosis

Minecraft 1.21.1 / NeoForge 21.1.219 / Java 21. Код находится в
`com.arcanc.biomorphosis.content.gui.framework`. Дополнительных зависимостей,
модулей и изменений PulseLib нет. Существующие экраны, AnimatedTexture,
контейнеры, слоты и сетевой протокол не используются фреймворком и не изменены.

## Архитектура и основные классы

| Пакет | Классы и назначение |
| --- | --- |
| `framework` | `GuiDocument`: логическое дерево, часы и взаимодействие независимо от Screen |
| `animation` | `AnimatedValue`, `Tween`, `Easing`, `Timeline`, `Playback`, `AnimationController`: свойства, композиция и независимые от TPS часы |
| `component` | `GuiElement`, `GuiContainer`, `GuiPanel`, `TexturedElement`, `AnimatedPanel`: локальные координаты, дерево и мышь; `ComponentAnimation`: fluent API; `GuiTransform`: affine math |
| `mesh` | `GuiMesh`, `Resolution`, `Uv`: неизменяемая индексированная сетка |
| `effect` | `GuiEffect`, `EffectParameters`, `DeformationSpace`, `BreathingEffect`, `MuscleContractionEffect`, `RippleEffect` |
| `shader` | `GuiMaterial`, `GuiMaterials`, `GuiShaders`: материалы и независимая клиентская регистрация |
| `render` | `GuiScene`: совместимый экранный адаптер; `GuiRenderContext`: отображение дерева без обновления времени/ввода; `GuiMeshRenderer`: draw calls и кеш VBO |

Дерево, часы, эффекты и ввод принадлежат GuiDocument, а GPU-кеш — GuiRenderContext.
GuiScene объединяет их для обычного экрана и сохраняет прежний API.
Обновлять документ можно без Screen, мира и отрисовки. Вызывать API следует
в клиентском потоке. `animation`, генератор сеток и affine math не требуют
игрового мира или работающего рендерера. Применение в World GUI описано в
[world-gui.md](world-gui.md).

## Создание панели и мышечного сокращения

```java
ResourceLocation texture = Database.rl("textures/gui/slime_background.png");
GuiScene gui = new GuiScene(width, height);
AnimatedPanel panel = gui.add(new AnimatedPanel(texture, 180, 80));
panel.position(20, 30);
panel.meshResolution(16, 8);
panel.material(GuiMaterials.organic(texture));

panel.addEffect(new BreathingEffect().period(3.5f).amplitude(0.015f));
MuscleContractionEffect muscle = panel.addEffect(
        new MuscleContractionEffect().strength(0.2f).radius(75).recovery(0.25f));
RippleEffect ripple = panel.addEffect(new RippleEffect().amplitude(4).speed(110));
panel.onClick((x, y) -> {
    muscle.trigger(x, y);
    ripple.trigger(x, y);
});

Playback movement = panel.animate()
        .moveTo(120, 80).scaleTo(1.05).rotateTo(0.04).fadeTo(0.9)
        .duration(350).easing(Easing.OUT_CUBIC).play();
```

`position` задаёт локальное положение относительно родителя. Обычные размеры и
параметры эффектов измеряются в GUI-пикселях; `rotation` — в радианах; `alpha`
при отрисовке ограничена диапазоном 0–1. Pivot по умолчанию — центр элемента,
его можно задать долями размера: `panel.pivot(0, 0)`.

Длительности `ComponentAnimation`, `Tween.to` и `Timeline.delay` — в
миллисекундах. Периоды/attack/hold/recovery эффектов и внутренние
`Animation.duration()` — в секундах. Амплитуда дыхания — доля меньшей стороны;
амплитуда ripple, радиусы и центры — пиксели. `muscle.axes(1, 0.5f)` задаёт
разную силу по осям. Для сокращения вокруг центра вызовите
`muscle.trigger(panel.width.get() / 2, panel.height.get() / 2)`.

Эффект возвращается из `addEffect`; его можно отключить через
`effect.enabled(false)` и удалить через `panel.removeEffect(effect)`.
Отключение приостанавливает его внутреннее время. Несколько экземпляров одного
типа суммируют смещения. Публичные `AnimatedValue` эффектов допускают обычные
tween-анимации:

```java
gui.animations().play(Tween.to(muscle.strength, 0.3, 500, Easing.EASE_IN_OUT));
```

## Timeline и воспроизведение

```java
Playback intro = gui.animations().play(Timeline.parallel(
        panel.animate().moveTo(120, 80).duration(350).build(),
        background.animate().fadeTo(0.5).duration(250).build()
).then(Timeline.delay(80))
 .then(details.animate().fadeTo(1).duration(200).build())
 .then(Timeline.callback(() -> onDetailsVisible())))
 .onComplete(() -> onIntroFinished());

intro.pause();
intro.resume();
intro.reverse();
intro.restart();
intro.repeat(Playback.Repeat.PING_PONG); // Также NONE и LOOP.
intro.stop();
```

Описания анимаций неизменяемые и повторно используемые; runtime-состояние
создаётся при каждом play. Tween считывает начальное значение при входе в свой
интервал. Новый tween перехватывает только свои свойства у предыдущего
воспроизведения. Предыдущие треки этих свойств больше не вмешиваются;
остальные свойства продолжают анимироваться. Полностью прерванные и завершённые
воспроизведения удаляются из контроллера. Одно свойство следует назначать
одному треку внутри одной parallel-группы.

`reverse()` меняет направление с текущей позиции, сохраняя захваченные
конечные точки. `restart()` создаёт новый переход от текущих значений.
`LOOP` воспроизводит захваченный диапазон с возвратом к его началу;
`PING_PONG` плавно меняет направление. Callback в timeline вызывается при
прямом прохождении точки, а `onComplete` — при достижении конечной границы
воспроизведения без повторения. Stop callback завершения не вызывает.

Часы используют разности `System.nanoTime()` и double delta time. Первый
кадр имеет delta=0; максимальный шаг — 100 мс. После зависания приложение
продолжает движение с ограниченным шагом вместо резкого скачка. Дыхательная
фаза периодически сворачивается, длительные мировые часы не преобразуются
во float. В патологических анимациях с микроскопическими длительностями
обработка ограничена 1024 переходами границ за кадр.

## Подключение к новому Screen

Создайте scene в `init()`, отрисовывайте после фонового `super.render(...)`,
передавайте мышь и закрывайте scene в `removed()`. При повторном init после
resize сначала закройте предыдущую scene. В 1.21.1 `Screen.render()` сам
вызывает `renderBackground()`; размещение scene перед ним приведёт к наложению
фонового blur поверх интерфейса.

```java
@Override
public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    super.render(graphics, mouseX, mouseY, partialTick);
    gui.render(graphics, mouseX, mouseY, partialTick);
}

@Override
public boolean mouseClicked(double x, double y, int button) {
    return gui.mouseClicked(x, y, button) || super.mouseClicked(x, y, button);
}

@Override
public void removed() {
    gui.close();
}
```

Аналогично передаются `mouseReleased`, `mouseDragged`, `mouseScrolled` и
при необходимости `mouseMoved`. GuiScene реализует `Renderable` и
`GuiEventListener`, поэтому в новом экране его также можно зарегистрировать
через `addRenderableOnly(gui)` и `addWidget(gui)`.

Для будущего декоративного слоя в AbstractContainerScreen задайте
`gui.root().position(leftPos, topPos)` и отрисуйте его в выбранном проходе
экрана. Scene учитывает входной pose GuiGraphics; координаты событий мыши
остаются экранными. Избегайте повторного добавления той же позиции через pose
и root. Никакой автоматизации vanilla Slot и mixin фреймворк не содержит.

## Дерево, слои и взаимодействие

`GuiContainer.add` создаёт единственного родителя; циклы запрещены.
`remove` освобождает поддерево и отменяет его текущие и отложенные треки.
Прямой `element.close()` делает то же самое: `closed()` становится true,
элемент отсоединяется от родителя, hover/capture отменяются, update/render/input
больше не направляются в его поддерево. Повторный close/remove безопасен.
Закрытие терминальное: повторные add/attach закрытого экземпляра запрещены;
для замены создавайте новый компонент. Нельзя присоединять компонент к уже
закрытому GuiDocument или добавлять эффекты закрытому элементу.

`GuiElement.close()` теперь final. Собственные ресурсы наследника освобождайте
в `protected void onClose()`; этот hook вызывается один раз, в том числе при
повторном входе из callback. При переопределении hook у наследников GuiContainer
нужно вызывать `super.onClose()` в finally, чтобы освобождались и дети. Ошибка
в hook одного ребёнка не отменяет закрытие остальных; исключение передаётся
вызывающему коду. Полный GUI завершайте через GuiScene/GuiDocument и владельца
presentation: закрытие компонента не закрывает эти независимые объекты.
Общая геометрия остаётся в ограниченном кеше presentation до его закрытия.
Hover-exit и pointer cancellation могут приходить при закрытии. Если callback
запускает новую анимацию самого элемента, сначала проверяйте `!element.closed()`;
запуск анимации уже закрытого экземпляра отклоняется.

Приоритет сортируется при изменении структуры/priority; равный приоритет
сохраняет порядок добавления. Мышь обходит дерево в обратном порядке;
принятый press захватывает соответствующую кнопку до release за пределами
элемента. Обратная affine-матрица учитывает вложенное вращение, масштабирование
и pivot; нулевой масштаб исключает элемент из hit-testing.
`globalX/globalY` теперь означают координаты внутри логического документа;
GuiScene отдельно обращает входной pose для экранных событий мыши.
Компоненты получают владельца через `document()`, renderer передаётся в
`draw(GuiRenderContext, GuiGraphics, float)`. Прежний hook
`draw(GuiGraphics, float)` сохранён для обычных компонентов и текста.

`AnimatedPanel.onHover(...)` работает самостоятельно, без onClick/onScroll.
Наведение выбирает одну верхнюю подходящую цель через `hoverHit`, а клик и
прокрутка используют прежний `hit`. Поэтому декоративная hover-only панель
может получить hover, а кнопка под ней — press/scroll и capture. Приоритет,
преобразования, hitPadding, clipping и lifecycle учитываются в обоих запросах.
Если под указателем только hover-only содержимое, press/scroll не потребляются;
World GUI оставляет соответствующее действие Minecraft доступным. Hover сам
по себе не создаёт capture. `hit`/`isMouseOver` сохраняют выбор цели действия.

```java
panel.onHover(hovered -> panel.tint(hovered ? 0xffb8d5a9 : 0xffb8879e));
```

У custom leaf-компонентов hoverHit по умолчанию вызывает существующий hit,
сохраняя пользовательский контур и обработку запроса. GuiContainer использует
общий обход для обоих запросов; его protected hoverable определяет только
собственную поверхность, дети выбираются независимо. Если наследник контейнера
переопределяет hit для особого контура, эту же маску нужно учитывать и в
hoverHit. Общая проверка прямоугольных границ доступна как containsPoint.

Создавайте фон, шейдерную поверхность и foreground отдельными детьми панели.
Деформация GLSL действует только на собственную сетку TexturedElement.
Обычные position/scale/rotation/alpha наследуются всеми детьми, включая текст.
Размер не является layout-правилом: изменение родителя не переразмечает детей.

`container.clip(true)` ограничивает детей через стек GuiGraphics scissor.
Рендер вычисляет AABB через фактический drawing pose, hit-testing — в
логических координатах документа. Для переноса и масштабирования viewport
эти области согласованы; при произвольном повороте viewport AABB является
приближением. Точного polygon/stencil clipping в первой версии нет.
Нелинейная деформация не меняет логический hit-box;
`panel.hitPadding(8)` расширяет его в локальных пикселях.

## Сетки, материалы и GPU

Resolution: SIMPLE 1×1, LOW 8×4, MEDIUM 16×8, HIGH 32×16;
`meshResolution(x, y)` допускает 1–256 сегментов по каждой оси.
Сетка содержит `(x+1)*(y+1)` общих вершин и `6*x*y` индексов.
CPU создаёт геометрию только при первом запросе плотности.
Кеш каждого renderer хранит до 32 нормализованных VBO/IBO с LRU-вытеснением.
Размер, UV, alpha и параметры деформации передаются отдельно;
анимация размера не создаёт новую геометрию.
Неактивные деформации используют 1×1, а vanilla fallback — обычный quad.

GuiMeshRenderer выполняет немедленный draw после передачи параметров.
Очередь vanilla отрисовки сбрасывается на границах компонентов и custom draw,
так что uniforms не могут перейти к другому элементу через отложенный буфер.
Все слоты built-in параметров записываются заново, включая нулевые.
Renderer сохраняет и восстанавливает shader selection/program, 12 texture units,
цвет, blend factors/equations, depth test/write, culling, scissor, VAO и array buffer.
Шейдеры принадлежат resource manager, а VBO — scene; F3+T обновляет shader
references через RegisterShadersEvent. Ошибка загрузки включает плоский
vanilla fallback, а не прерывает отрисовку экрана.

`GuiMaterial` определяет texture, shader supplier, прозрачность, поддержанные
эффекты и формат POSITION_TEX_COLOR. Organic комбинирует все три эффекта за
один проход. Есть специализированный breathing-материал и flat fallback.
Для нового GLSL-материала реализуйте GuiMaterial; `upload` получает общий
EffectParameters. Пользовательский GuiEffect может заполнить восемь
`custom(slot, x, y, z, w)` vec4-слотов; для геометрического эффекта вызовите
`parameters.requireDeformation()`. Изменения GL остаются задачей renderer.

Лимиты одного элемента: 4 breathing, 4 muscle, 8 одновременно активных
ripple-импульсов. Один RippleEffect хранит кольцо из 4 импульсов: при переполнении
заменяет старейший. Переполнение общего пакета явно сообщает об ошибке.

UV не деформируются: геометрические функции работают с пикселями, а выборка
текстуры — с отдельным UV-прямоугольником. Для атласа используйте
`GuiMesh.Uv.pixels(x, y, w, h, atlasWidth, atlasHeight)` с inset в половину texel
или готовые безопасные границы sprite. Texture pack с mipmaps требует
собственных корректных отступов атласа на всех mip-уровнях.

`DeformationSpace(width, height)` и `element.deformationSpace(space, offsetX, offsetY)`
задают общую локальную область соседних поверхностей. С одинаковыми эффектами,
согласованными смещениями и общей affine-системой координат их общая граница
вычисляется одинаково. Эффект можно разделять между элементами одной scene:
его часы обновятся один раз за кадр. Координаты trigger при этом должны быть
переведены автором GUI в общий domain. Sharing состояния между отдельными
scene с разными часами не предусмотрен.

## Импорт GLSL для 1.21.1

Единственный исходник функций:
`src/main/resources/assets/biomorphosis/shaders/include/gui_deformations.glsl`.
Он содержит breathing, muscle contraction, surface ripple и sine displacement.

Актуальная ветка использует штатный патч NeoForge 21.1.219
`ClientHooks.getShaderImportLocation`. Вершинные шейдеры находятся в обычных
ресурсах `shaders/core` и подключают общий исходник через
`#moj_import <biomorphosis:gui_deformations.glsl>`.
Задачи генерации, отдельного каталога шаблонов и ручного копирования функций
нет. World GUI использует тот же общий исходник.

## Границы применения

Точная полигональная обрезка, layout engine, keyboard narration и автоматическое
движение vanilla Slot не входят в возможности фреймворка. Элементы и поверхности
создаются кодом использующего их интерфейса.

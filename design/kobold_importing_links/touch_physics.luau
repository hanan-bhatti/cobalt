-- Real-time spring touch physics & playful idle life for Cobalt (Filing Links)

type Spring = {
    pos: number,
    vel: number,
    target: number,
}

type TouchPhysics = {
    context: Context?,
    vm: ViewModel?,
    elapsed: number,
    blinkTimer: number,
    dragMode: string, -- "none" | "card" | "tray" | "mascot"
    grabOffsetX: number,
    grabOffsetY: number,
    pointerX: number,
    pointerY: number,
    lastPointerX: number,
    pointerActive: boolean,

    -- Springs (values in 2048-space for x/y, radians for rot, factor for scale)
    bodyX: Spring,
    bodyY: Spring,
    bodyScaleX: Spring,
    bodyScaleY: Spring,
    bodyRot: Spring,

    pupilX: Spring,
    pupilY: Spring,
    eyeScaleY: Spring,

    tailRot: Spring,
    hornRot: Spring,

    cardX: Spring,
    cardY: Spring,
    cardRot: Spring,
    cardScale: Spring,

    trayY: Spring,
    trayScaleX: Spring,
    trayScaleY: Spring,
    trayRot: Spring,

    stackBackY: Spring,
    stackMidY: Spring,
    stackFrontY: Spring,
    stackFrontRot: Spring,

    sparkScale: Spring,
    sparkRot: Spring,

    -- ViewModel property handles
    pBodyX: Property<number>?,
    pBodyY: Property<number>?,
    pBodyScaleX: Property<number>?,
    pBodyScaleY: Property<number>?,
    pBodyRot: Property<number>?,
    pPupilX: Property<number>?,
    pPupilY: Property<number>?,
    pEyeScaleY: Property<number>?,
    pTailRot: Property<number>?,
    pHornRot: Property<number>?,
    pCardX: Property<number>?,
    pCardY: Property<number>?,
    pCardRot: Property<number>?,
    pCardScaleX: Property<number>?,
    pCardScaleY: Property<number>?,
    pTrayY: Property<number>?,
    pTrayScaleX: Property<number>?,
    pTrayScaleY: Property<number>?,
    pTrayRot: Property<number>?,
    pStackBackY: Property<number>?,
    pStackMidY: Property<number>?,
    pStackFrontY: Property<number>?,
    pStackFrontRot: Property<number>?,
    pSparkScaleX: Property<number>?,
    pSparkScaleY: Property<number>?,
    pSparkRot: Property<number>?,
    pShadowScaleX: Property<number>?,
}

local function makeSpring(initial: number): Spring
    return { pos = initial, vel = 0, target = initial }
end

local function stepSpring(s: Spring, stiffness: number, damping: number, dt: number)
    local force = (s.target - s.pos) * stiffness - s.vel * damping
    s.vel += force * dt
    s.pos += s.vel * dt
end

local function clamp(v: number, lo: number, hi: number): number
    if v < lo then
        return lo
    elseif v > hi then
        return hi
    end
    return v
end

local function setProp(prop: Property<number>?, val: number)
    if prop ~= nil then
        prop.value = val
    end
end

local function init(self: TouchPhysics, context: Context): boolean
    self.context = context
    local vm = context:viewModel()
    if vm == nil then
        return true
    end
    self.vm = vm

    self.pBodyX = vm:getNumber('bodyX')
    self.pBodyY = vm:getNumber('bodyY')
    self.pBodyScaleX = vm:getNumber('bodyScaleX')
    self.pBodyScaleY = vm:getNumber('bodyScaleY')
    self.pBodyRot = vm:getNumber('bodyRot')

    self.pPupilX = vm:getNumber('pupilX')
    self.pPupilY = vm:getNumber('pupilY')
    self.pEyeScaleY = vm:getNumber('eyeScaleY')

    self.pTailRot = vm:getNumber('tailRot')
    self.pHornRot = vm:getNumber('hornRot')

    self.pCardX = vm:getNumber('cardX')
    self.pCardY = vm:getNumber('cardY')
    self.pCardRot = vm:getNumber('cardRot')
    self.pCardScaleX = vm:getNumber('cardScaleX')
    self.pCardScaleY = vm:getNumber('cardScaleY')

    self.pTrayY = vm:getNumber('trayY')
    self.pTrayScaleX = vm:getNumber('trayScaleX')
    self.pTrayScaleY = vm:getNumber('trayScaleY')
    self.pTrayRot = vm:getNumber('trayRot')

    self.pStackBackY = vm:getNumber('stackBackY')
    self.pStackMidY = vm:getNumber('stackMidY')
    self.pStackFrontY = vm:getNumber('stackFrontY')
    self.pStackFrontRot = vm:getNumber('stackFrontRot')

    self.pSparkScaleX = vm:getNumber('sparkScaleX')
    self.pSparkScaleY = vm:getNumber('sparkScaleY')
    self.pSparkRot = vm:getNumber('sparkRot')
    self.pShadowScaleX = vm:getNumber('shadowScaleX')

    return true
end

local function triggerCardRipple(self: TouchPhysics, intensity: number)
    self.trayScaleY.vel -= 1.2 * intensity
    self.trayScaleX.vel += 0.7 * intensity
    self.trayY.vel += 140 * intensity
    self.stackFrontY.vel -= 260 * intensity
    self.stackMidY.vel -= 190 * intensity
    self.stackBackY.vel -= 130 * intensity
    self.stackFrontRot.vel += 0.9 * intensity
end

local function hitTestZone(x: number, y: number): string
    -- Held link card zone (500x500 artboard space)
    if x >= 245 and x <= 425 and y >= 230 and y <= 355 then
        return "card"
    end
    -- Filing tray and stacked cards zone
    if x >= 205 and x <= 465 and y >= 340 and y <= 475 then
        return "tray"
    end
    -- Cobalt mascot zone
    if x >= 60 and x <= 345 and y >= 40 and y <= 450 then
        return "mascot"
    end
    return "none"
end

local function pointerDown(self: TouchPhysics, event: PointerEvent)
    local px = event.position.x
    local py = event.position.y
    self.pointerX = px
    self.pointerY = py
    self.lastPointerX = px
    self.pointerActive = true

    local zone = hitTestZone(px, py)
    self.dragMode = zone

    if zone == "card" then
        self.grabOffsetX = px
        self.grabOffsetY = py
        self.cardScale.target = 1.10
        self.cardScale.vel += 1.4
        self.sparkScale.vel += 2.2
        self.bodyScaleY.vel += 0.9
        self.tailRot.vel += 2.5
        event:hit()
    elseif zone == "tray" then
        self.grabOffsetX = px
        self.grabOffsetY = py
        self.trayScaleY.target = 0.92
        self.trayScaleX.target = 1.05
        self.trayY.target = 22
        self.stackFrontY.vel -= 320
        self.stackMidY.vel -= 220
        self.stackBackY.vel -= 140
        self.stackFrontRot.vel += (px - 330) * 0.015
        self.tailRot.vel -= 1.8
        event:hit()
    elseif zone == "mascot" then
        self.grabOffsetX = px
        self.grabOffsetY = py
        -- Grounded volume-preserving squash & stretch (feet stay planted)
        self.bodyScaleX.target = 1.10
        self.bodyScaleY.target = 0.89
        self.bodyY.target = 0
        self.eyeScaleY.pos = 0.25
        self.eyeScaleY.vel = -1.5
        self.tailRot.vel += 4.2
        self.hornRot.vel += 1.8
        self.sparkScale.target = 1.24
        self.sparkScale.vel += 2.5
        event:hit()
    end
end

local function pointerMove(self: TouchPhysics, event: PointerEvent)
    local px = event.position.x
    local py = event.position.y
    local dx = px - self.lastPointerX
    self.pointerX = px
    self.pointerY = py
    self.lastPointerX = px
    self.pointerActive = true

    if self.dragMode == "card" then
        local dragX = clamp((px - self.grabOffsetX) * 4.0, -240, 260)
        local dragY = clamp((py - self.grabOffsetY) * 4.0, -220, 200)
        self.cardX.target = dragX
        self.cardY.target = dragY
        self.cardRot.target = clamp(dragX * 0.0014 + dx * 0.012, -0.38, 0.38)
        self.bodyRot.target = clamp(dragX * 0.00025, -0.07, 0.07)
        event:hit()
    elseif self.dragMode == "tray" then
        local dragX = clamp((px - self.grabOffsetX) * 2.5, -90, 90)
        local dragY = clamp((py - self.grabOffsetY) * 2.0, -40, 20)
        self.trayRot.target = clamp(dragX * 0.0012, -0.09, 0.09)
        self.stackFrontRot.target = clamp(dragX * 0.0024, -0.16, 0.16)
        self.stackFrontY.target = clamp(dragY * 1.1, -40, 12)
        self.stackMidY.target = clamp(dragY * 0.75, -28, 10)
        self.stackBackY.target = clamp(dragY * 0.45, -18, 8)
        event:hit()
    elseif self.dragMode == "mascot" then
        local dragX = clamp((px - self.grabOffsetX) * 1.8, -80, 80)
        self.bodyX.target = dragX * 0.4
        self.bodyY.target = 0
        self.bodyRot.target = clamp(dragX * 0.0013, -0.14, 0.14)
        self.hornRot.target = clamp(dragX * 0.0016, -0.18, 0.18)
        self.tailRot.vel += dx * 0.06
        event:hit()
    end
end

local function releaseInteraction(self: TouchPhysics)
    if self.dragMode == "card" then
        triggerCardRipple(self, 0.85)
    elseif self.dragMode == "tray" then
        triggerCardRipple(self, 1.1)
    elseif self.dragMode == "mascot" then
        self.bodyScaleX.vel -= 1.4
        self.bodyScaleY.vel += 1.6
        self.tailRot.vel -= 3.0
    end

    self.dragMode = "none"
    self.bodyX.target = 0
    self.bodyY.target = 0
    self.bodyScaleX.target = 1
    self.bodyScaleY.target = 1
    self.bodyRot.target = 0
    self.hornRot.target = 0

    self.cardX.target = 0
    self.cardY.target = 0
    self.cardRot.target = 0
    self.cardScale.target = 1

    self.trayY.target = 0
    self.trayScaleX.target = 1
    self.trayScaleY.target = 1
    self.trayRot.target = 0
    self.stackBackY.target = 0
    self.stackMidY.target = 0
    self.stackFrontY.target = 0
    self.stackFrontRot.target = 0
    self.sparkScale.target = 1
end

local function pointerUp(self: TouchPhysics, event: PointerEvent)
    if self.dragMode ~= "none" then
        releaseInteraction(self)
        event:hit()
    end
end

local function pointerExit(self: TouchPhysics, event: PointerEvent)
    self.pointerActive = false
    if self.dragMode ~= "none" then
        releaseInteraction(self)
    end
end

local function advance(self: TouchPhysics, seconds: number): boolean
    local dt = clamp(seconds, 0.001, 0.033)
    self.elapsed += dt
    self.blinkTimer += dt

    -- Grounded idle breathing & playful motion (feet stay planted, no floating)
    local breath = math.sin(self.elapsed * 2.1)
    local tailWave = math.sin(self.elapsed * 2.8)

    local idleBodyScaleY = 1 + breath * 0.014
    local idleBodyScaleX = 1 - breath * 0.009
    local idleTailRot = tailWave * 0.045
    local idleCardRot = breath * 0.012

    -- Periodic blink every ~3.4s
    if self.dragMode ~= "mascot" then
        if self.blinkTimer >= 3.4 then
            self.blinkTimer = 0
            self.eyeScaleY.pos = 0.08
            self.eyeScaleY.vel = 0
        end
        self.eyeScaleY.target = 1
    else
        self.eyeScaleY.target = 0.25
    end

    -- Pointer eye tracking (clamped tightly inside eye whites)
    if self.pointerActive then
        local normX = clamp((self.pointerX - 245) / 210, -1, 1)
        local normY = clamp((self.pointerY - 235) / 210, -1, 1)
        self.pupilX.target = normX * 14
        self.pupilY.target = normY * 12
    else
        self.pupilX.target = 0
        self.pupilY.target = 0
    end

    -- Step all springs (stiffness, damping)
    stepSpring(self.bodyX, 240, 18, dt)
    stepSpring(self.bodyY, 240, 16, dt)
    stepSpring(self.bodyScaleX, 320, 15, dt)
    stepSpring(self.bodyScaleY, 320, 15, dt)
    stepSpring(self.bodyRot, 220, 15, dt)

    stepSpring(self.pupilX, 280, 22, dt)
    stepSpring(self.pupilY, 280, 22, dt)
    stepSpring(self.eyeScaleY, 420, 24, dt)

    stepSpring(self.tailRot, 180, 10, dt)
    stepSpring(self.hornRot, 220, 14, dt)

    stepSpring(self.cardX, 260, 16, dt)
    stepSpring(self.cardY, 260, 16, dt)
    stepSpring(self.cardRot, 210, 13, dt)
    stepSpring(self.cardScale, 320, 16, dt)

    stepSpring(self.trayY, 260, 17, dt)
    stepSpring(self.trayScaleX, 300, 16, dt)
    stepSpring(self.trayScaleY, 300, 16, dt)
    stepSpring(self.trayRot, 220, 15, dt)

    -- Staggered spring frequencies for realistic card-stack cascade
    stepSpring(self.stackBackY, 190, 12, dt)
    stepSpring(self.stackMidY, 240, 13, dt)
    stepSpring(self.stackFrontY, 300, 14, dt)
    stepSpring(self.stackFrontRot, 260, 13, dt)

    stepSpring(self.sparkScale, 280, 13, dt)
    stepSpring(self.sparkRot, 200, 14, dt)

    -- Push combined grounded idle + spring physics to ViewModel properties
    local finalBodyScaleX = self.bodyScaleX.pos * idleBodyScaleX
    local finalBodyScaleY = self.bodyScaleY.pos * idleBodyScaleY

    setProp(self.pBodyX, self.bodyX.pos)
    setProp(self.pBodyY, self.bodyY.pos)
    setProp(self.pBodyScaleX, finalBodyScaleX)
    setProp(self.pBodyScaleY, finalBodyScaleY)
    setProp(self.pBodyRot, self.bodyRot.pos)

    setProp(self.pPupilX, self.pupilX.pos)
    setProp(self.pPupilY, self.pupilY.pos)
    setProp(self.pEyeScaleY, clamp(self.eyeScaleY.pos, 0.06, 1.15))

    setProp(self.pTailRot, self.tailRot.pos + idleTailRot)
    setProp(self.pHornRot, self.hornRot.pos)

    setProp(self.pCardX, self.cardX.pos)
    setProp(self.pCardY, self.cardY.pos)
    setProp(self.pCardRot, self.cardRot.pos + idleCardRot)
    setProp(self.pCardScaleX, self.cardScale.pos)
    setProp(self.pCardScaleY, self.cardScale.pos)

    setProp(self.pTrayY, self.trayY.pos)
    setProp(self.pTrayScaleX, self.trayScaleX.pos)
    setProp(self.pTrayScaleY, self.trayScaleY.pos)
    setProp(self.pTrayRot, self.trayRot.pos)

    setProp(self.pStackBackY, clamp(self.stackBackY.pos, -24, 10))
    setProp(self.pStackMidY, clamp(self.stackMidY.pos, -32, 12))
    setProp(self.pStackFrontY, clamp(self.stackFrontY.pos, -42, 14))
    setProp(self.pStackFrontRot, self.stackFrontRot.pos)

    setProp(self.pSparkScaleX, self.sparkScale.pos)
    setProp(self.pSparkScaleY, self.sparkScale.pos)
    setProp(self.pSparkRot, self.sparkRot.pos)
    setProp(self.pShadowScaleX, 1 + (finalBodyScaleX - 1) * 0.45)

    return true
end

function draw(self: TouchPhysics, renderer: Renderer) end

return function(context: Context): Layout<TouchPhysics>
    return {
        context = nil,
        vm = nil,
        elapsed = 0,
        blinkTimer = 0,
        dragMode = "none",
        grabOffsetX = 0,
        grabOffsetY = 0,
        pointerX = 250,
        pointerY = 250,
        lastPointerX = 250,
        pointerActive = false,

        bodyX = makeSpring(0),
        bodyY = makeSpring(0),
        bodyScaleX = makeSpring(1),
        bodyScaleY = makeSpring(1),
        bodyRot = makeSpring(0),

        pupilX = makeSpring(0),
        pupilY = makeSpring(0),
        eyeScaleY = makeSpring(1),

        tailRot = makeSpring(0),
        hornRot = makeSpring(0),

        cardX = makeSpring(0),
        cardY = makeSpring(0),
        cardRot = makeSpring(0),
        cardScale = makeSpring(1),

        trayY = makeSpring(0),
        trayScaleX = makeSpring(1),
        trayScaleY = makeSpring(1),
        trayRot = makeSpring(0),

        stackBackY = makeSpring(0),
        stackMidY = makeSpring(0),
        stackFrontY = makeSpring(0),
        stackFrontRot = makeSpring(0),

        sparkScale = makeSpring(1),
        sparkRot = makeSpring(0),

        pBodyX = nil,
        pBodyY = nil,
        pBodyScaleX = nil,
        pBodyScaleY = nil,
        pBodyRot = nil,
        pPupilX = nil,
        pPupilY = nil,
        pEyeScaleY = nil,
        pTailRot = nil,
        pHornRot = nil,
        pCardX = nil,
        pCardY = nil,
        pCardRot = nil,
        pCardScaleX = nil,
        pCardScaleY = nil,
        pTrayY = nil,
        pTrayScaleX = nil,
        pTrayScaleY = nil,
        pTrayRot = nil,
        pStackBackY = nil,
        pStackMidY = nil,
        pStackFrontY = nil,
        pStackFrontRot = nil,
        pSparkScaleX = nil,
        pSparkScaleY = nil,
        pSparkRot = nil,
        pShadowScaleX = nil,

        init = init,
        advance = advance,
        draw = draw,
        pointerDown = pointerDown,
        pointerMove = pointerMove,
        pointerUp = pointerUp,
        pointerExit = pointerExit,
    }
end

--============================================================================--

-- The file path to fishTextAssets
local assetsPath = "fishTextAssets"

local fishText = require(assetsPath..".fishText")
local defaultDialog = fishText.defaultDialog

--============================================================================--

-- Creates a new custom dialog using the default one provided.
local customDialog = setmetatable({}, { __index = defaultDialog })
customDialog.__index = customDialog

--To add a custom font, drag the texture and lua file into fishTextAssets.fonts, then import the texture into the fishTextAssets.fontModel bbmodel file.
--customDialog.font = require(assetsPath..".fonts.template")

customDialog.textScale = 0.4
customDialog.tracking = 1
customDialog.spaceWidth = 5
customDialog.lineSpacing = 12

-- Amount of letters before starting a new line at the next space.
customDialog.minWrap = 35
-- Absolute maximum amount of letters before forcibly starting a new line mid word.
customDialog.maxWrap = 60

-- Amount of ticks before the text despawns.
customDialog.despawnTime = 40
-- Message length multiplied by "despawnLengthMult" gets added to the despawn time, so that longer words take more time to despawn. Set to 0 to disable it and only use "despawnTime" instead.
customDialog.despawnLengthMult = 1

-- Default text formatting.
customDialog.textColor = "#D198F7"
customDialog.textOutlineColor = "#6250B3"-- Set to nil to remove outline
customDialog.textBold = false
customDialog.textItalic = false
customDialog.textHasShadow = false
customDialog.textSeeThrough = true

-- Intro & outro animation duration.
customDialog.introDuration = 8
customDialog.outroDuration = 10

customDialog.pauseLetters = {
    [","] = 4,
    ["."] = 7,
    ["!"] = 7,
    ["?"] = 7,
}

--============================================================================--

local textFormatting = {
    {
        formatting = {
            ["color"] = "#FF0000",
            ["outlineColor"] = "#600080",
            ["italic"] = true,
            ["bold"] = false,
            ["tags"] = {
                ["shaky"] = true,
            },
        },
        strings = {
            "lazy"
        }
    },
    {
        formatting = {
            ["color"] = "#FFFED8",
            ["outlineColor"] = "#ECB622",
            ["tags"] = {
                ["wavy"] = true,
            },
        },
        strings = {
            "jumps"
        }
    },
    {
        formatting = {
            ["color"] = "#F879BF",
            ["outlineColor"] = "#9922C9",
            ["bold"] = true,
            ["tags"] = {
                ["wobbly"] = true,
            },
        },
        strings = {
            "quick"
        }
    },
}

local dialogPitch = 2
local dialogPitchVariation = 0.3
local dialogVolume = 0.07
local defaultDialogAudio = "entity.cat.ambient"
local specialDialogAudio = "block.amethyst_block.chime"
local dialogAudio = {}

local textAnimations = {
    ["shaky"] = function(letter, tick, intro, outro, _)
        local power = 1 + (intro*5)
        letter.pos = vec(math.random()-0.5, math.random()-0.5, 0)*power
    end,
    ["wavy"] = function(letter, tick, intro, outro, _)
        local p = math.abs(math.sin(tick/3 + letter.i/2))*2
        letter.pos = vec(0, p, 0)
    end,
    ["wobbly"] = function(letter, tick, intro, outro, _)
        local p = math.sin(tick/5 + letter.i*0.5)*1.5

        local s = math.sin(tick/3 + letter.i)*0.2
        local c = math.cos(tick/3 + letter.i)*0.2
        letter.scale = vec(1+c, 1+s, 1)
        letter.pos = letter.pos + vec(c*4, s*4 + p, 1)
        letter.rot = vec(0, 0, 0)
    end,
}

--============================================================================--
local textFormattingMapped = {}--Don't touch

-- Runs right before the first letter of a new word starts
function customDialog:onWordInit(word)

    local formatting = textFormattingMapped[string.lower(word.string)]
    if formatting then
        for key, value in pairs(formatting) do
            word[key] = value
        end
    end

    if word.tags.wavy then
        local snd = sounds[specialDialogAudio]
            :setSubtitle(player:getName().." speaks")
            :setPitch(1.1 + (math.random()-0.5)*0.3)
            :setVolume(2)
            :setPos(player:getPos())
            :play()
    end
end

-- Runs when a letter spawns
function customDialog:onLetterInit(letter, letterIndex, wordIndex, totalIndex, lineIndex)
    letter.i = totalIndex-- Saves the letters index to be used for the text animation
    letter.word.rng = math.random()
    letter.rng = math.random()

    --Dialog audio
    if not self.muted and player:isLoaded() and letter.string ~= " " then
        local sound = dialogAudio[string.lower(letter.string)] or defaultDialogAudio
        local snd = sounds[sound]
            :setSubtitle(player:getName().." speaks")
            :setPitch(dialogPitch + (math.random()-0.5)*2 * dialogPitchVariation)
            :setVolume(dialogVolume)
            :setPos(player:getPos())
            :play()
    end
end

function customDialog:onLetterTick(letter, tick, intro, outro)
    local p = math.sin(tick/8 + letter.word.rng*7 - 0.5)*0.5
    local r = math.sin(tick/8 + letter.word.rng*7)*10

    local expIntro = fishText.easingFuncs.backIn(intro)
    local sinOutro = fishText.easingFuncs.backIn(outro)

    -- Applies default animation
    letter.pos = vec(0, p, 0)
    letter.rot = vec(0, 0, r)
    letter.scale = vec(1, 1, 1)

    -- Applies other animations from textAnimations depending on tag
    for tag, value in pairs(letter.word.tags) do
        textAnimations[tag](letter, tick, intro, outro, value)
    end

    -- Applies intro & outro animations
    letter.pos = letter.pos + vec(
        -(sinOutro * 4), 
        expIntro*4 - (sinOutro * 4) + letter.rng*16 * sinOutro, 
        0
    )
    letter.scale = letter.scale + vec(
        -expIntro - sinOutro, 
        expIntro - sinOutro, 
        0
    )
end

--Not used, uncomment if needed
--[[

function customDialog:onLetterRender(letter, d)
end

function customDialog:onLetterRemove(letter)
end

]]

for i, formatTable in pairs(textFormatting) do
    for _, string in pairs(formatTable.strings) do
        textFormattingMapped[string] = formatTable.formatting
    end
    formatTable.strings = nil
    formatTable.formatting = nil
end
textFormatting = nil

--============================================================================--

function customDialog.new(parent)
    local obj = setmetatable(defaultDialog.new(parent), customDialog)
    obj.muted = false-- Custom "muted" property for the dialog audio
    return obj
end

function customDialog:onWrite()
    -- This function will run for every dialog instace, if you have subtitles that means this runs twice, so lets return it if it's not the primary one
    if fishText.primaryInstance ~= self then return end
    nameplate.Entity:setVisible(false)
end
-- Runs when the text is cleared, writing a new message will clear text but wont run this function, only onWrite(). 
function customDialog:onClear()
    if fishText.primaryInstance ~= self then return end
    nameplate.Entity:setVisible(true)
end

--Not used, uncomment if needed
--[[

-- Runs when the last letter of the message has spawned (When you stop talking basically, useful for speaking animations)
function customDialog:onStopped()
end

]]

return customDialog
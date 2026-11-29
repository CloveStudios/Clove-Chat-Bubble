
-- This is an example dialog that has no included formatting logic. DIY

--============================================================================--

-- The file path to fishTextAssets
local assetsPath = "fishTextAssets"

local fishText = require(assetsPath..".fishText")
local defaultDialog = fishText.defaultDialog

--============================================================================--

-- Creates a new custom dialog using the default one provided.
local customDialog = setmetatable({}, { __index = defaultDialog })
customDialog.__index = customDialog

--customDialog.font = require(assetsPath..".fonts.template")

customDialog.textScale = 0.4
customDialog.tracking = 0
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
customDialog.textColor = "#FFFFFF"
customDialog.textOutlineColor = "#000000"-- Set to nil to remove outline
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

-- Runs before onWordInit, return false to not show the word. 
function customDialog:onWordPreInit(word)
    return true
end

-- Runs right before the first letter of a new word starts
function customDialog:onWordInit(word)

end

-- Runs when a letter spawns
function customDialog:onLetterInit(letter, letterIndex, wordIndex, totalIndex, lineIndex)
    
end

function customDialog:onLetterTick(letter, tick, intro, outro)
    local p = math.sin(tick/4) * 0.5
    letter.pos = vec(0, p, 0)
end

function customDialog:onLetterRender(letter, d)

end

function customDialog:onLetterRemove(letter)

end

--============================================================================--

function customDialog.new(parent)
    local obj = setmetatable(defaultDialog.new(parent), customDialog)
    return obj
end

function customDialog:onWrite()
    -- This function will run for every dialog instace, if you have subtitles that means this runs twice, so lets return it if it's not the primary one
    if fishText.primaryInstance ~= self then return end
    
end

-- Runs when the text is cleared, writing a new message will clear text but wont run this function, only onWrite(). 
function customDialog:onClear()
    if fishText.primaryInstance ~= self then return end
    
end

-- Runs when the last letter of the message has spawned (When you stop talking basically, useful for speaking animations)
function customDialog:onStopped()

end


return customDialog
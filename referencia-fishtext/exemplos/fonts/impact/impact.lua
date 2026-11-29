
-- The file path to fishTextAssets
local assetsPath = "fishTextAssets"

local fishText = require(assetsPath..".fishText")

-- Add the letters that are in the texture into this list. Right to left, top to bottom
local letters = {
    "fallback", "!", '"', "#", "$", "%", "&", "'", "(", ")", "*", "+", ",", "-", ".", "/",
    "0", "1", "2", "3", "4", "5", "6", "7", "8", "9", ":", ";", "<", "=", ">", "?", 
    "@", "A","B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L", "M", "N", "O", 
    "P", "Q","R", "S", "T", "U", "V", "W", "X", "Y", "Z", "[", "\\", "]", "^", "_", 
    "`", "a","b", "c", "d", "e", "f", "g", "h", "i", "j", "k", "l", "m", "n", "o", 
    "p", "q","r", "s", "t", "u", "v", "w", "x", "y", "z", "{", "|", "}", "~", nil, 
}

-- 8 is full width (but you can go beyond that), changing font resolution does not affect width. 
local letterWidths = {
    ["fallback"] = 5,
    ["M"] = 8,
    ["W"] = 8,
    ["m"] = 7,
    ["w"] = 7,
    ["I"] = 3,
    ["l"] = 3,
    ["i"] = 3,
    ["j"] = 3,
    ["t"] = 4,
    ["f"] = 4,
    ["."] = 4,
    [","] = 4,
    ["!"] = 4,
    ["?"] = 5,
}

local font = fishText.templateFont.new(
    textures[assetsPath..".fonts.template"],   -- Font texture
    32,                  -- Font letter resolution
    letters,            -- Letter list
    letterWidths        -- Letter widths
)
font.renderType = nil
--"TRANSLUCENT_CULL"
--"CUTOUT_CULL"
--"CUTOUT_EMISSIVE_SOLID"
--"EMISSIVE"


return font
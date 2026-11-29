
-- Plays a sound when SOMEONE ELSE says your name using fishText, you do not need fishText yourself to use this script


if host:isHost() == false then return end
    

local pingSound = "block.note_block.bell"
local soundPitch = 1.2
local soundVolume = 0.5
local soundAttenuation = 0.5
local triggers = {
    "steve",
    "steven",
    "steve minecraft",
    "minecraft steve"
}


-------------------------------------------

local function onSend(UUID, message)
    for _, string in ipairs(triggers) do
        if string.match(message, "%f[%w]"..string.."%f[%W]") then
            
            local pos
            local plr = world.getEntity(UUID)
            if plr then
                pos = plr:getPos()
            else
                pos = player:getPos()
            end

            local snd = sounds[pingSound]
            snd:setVolume(soundVolume)
            snd:setPitch(soundPitch)
            snd:setAttenuation(soundAttenuation)
            snd:setPos(pos)
            snd:play()
            break
        end
    end
end

local function onDespawn(UUID)
    
end

-------------------------------------------

local ownUUID
events.ENTITY_INIT:register(function ()
    ownUUID = player:getUUID()
end)

local lastMessages = {}
events.TICK:register(function ()
    local messages = {}

    for _, plr in pairs(world.getPlayers()) do
        local vars = plr:getVariable("fishText")
        local message = vars and vars.message
        if message then
            local UUID = plr:getUUID()

            if UUID ~= ownUUID and (lastMessages[UUID] == nil or lastMessages[UUID] ~= message) then
                onSend(UUID, message)
            end

            messages[UUID] = message
        end
    end

    for UUID, message in pairs(lastMessages) do
        if messages[UUID] == nil then
            onDespawn(UUID)
        end
    end

    lastMessages = messages
end)


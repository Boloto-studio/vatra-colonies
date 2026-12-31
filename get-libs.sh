#!/bin/sh
# Downloads the mod jars needed to compile into libs/, from their official sources, and checks their SHA-256.
set -eu
cd "$(dirname "$0")"
mkdir -p libs

get() { # file name, SHA-256, URL
    if echo "$2  libs/$1" | sha256sum --check --status 2>/dev/null; then
        echo "$1: already there"
        return
    fi
    curl --fail --silent --show-error --location --retry 3 --output "libs/$1.part" "$3"
    echo "$2  libs/$1.part" | sha256sum --check --quiet
    mv "libs/$1.part" "libs/$1"
    echo "$1: downloaded"
}

ldt=https://ldtteam.jfrog.io/ldtteam/modding/com/ldtteam
curse=https://cursemaven.com/curse/maven

get minecolonies-1.1.835.jar 6e97f67a30791ff669af449e69df49943602e7ed9e01a5e1a62355dd301ee43e \
    $ldt/minecolonies/1.20.1-1.1.835-snapshot/minecolonies-1.20.1-1.1.835-snapshot.jar
get structurize-1.0.765.jar 7992d30912b81c4af267117835b3654dbdcabeda047eb158ac9607503d1408df \
    $ldt/structurize/1.20.1-1.0.765-snapshot/structurize-1.20.1-1.0.765-snapshot.jar
get blockui-1.0.156.jar f3be9cf9be0dc8d5a4a11dc4e18a5ef53a96d5c802c263cb7637e2f69ddfb85b \
    $ldt/blockui/1.20.1-1.0.156-RELEASE/blockui-1.20.1-1.0.156-RELEASE.jar
get sereneseasons-9.1.0.1.jar 2d9a5861f2eb4006cbcb0f1476b3ecd2dd6e605100806f4b530d6ec0dcc50132 \
    $curse/serene-seasons-291874/6229152/serene-seasons-291874-6229152.jar
get glitchcore-1.jar e42a8b513da08a910c133caeafad9fc2fcc22fdaaa2eb3e2516e9112a5a0db61 \
    $curse/glitchcore-955399/5787839/glitchcore-955399-5787839.jar
get dynamictrees-1.4.1.jar 69482e6529d0475e66dc505fa06bd299c7ba5e1465a1c1009fc2077f23fa360c \
    https://cdn.modrinth.com/data/vdjF5PL5/versions/lapE8mRF/DynamicTrees-1.20.1-1.4.1.jar
get puffish_skills-0.15.1.jar 67ec6eacc220ad051de6e3a378e6a4cc966e407ff7d0fcaf98fde95e761be062 \
    https://cdn.modrinth.com/data/hqQqvaa4/versions/Ml2BrXHx/puffish_skills-0.15.1-1.20-forge.jar
get epicfight-20.9.7.jar e9ae9a84d5b7072fc3109073cfde0ed630e445f665de72953777fa62d3d875bc \
    https://cdn.modrinth.com/data/vu3NZ5Ma/versions/s6BQ9MWw/epicfight-forge-20.9.7-1.20.1.jar
get irons_spellbooks-3.4.0.7.jar 4a3ab36c02a128761f585e4719d6364a3aa3a10ffd6c8357b597c1aa52ace9d8 \
    https://cdn.modrinth.com/data/s4OWxYQQ/versions/84HmrYr3/irons_spellbooks-1.20.1-3.4.0.7.jar
get bountiful-6.0.4.jar ba171d8cf146faa138563b4b7114742e1589fc444fce7503a1779eb80a8a4765 \
    https://cdn.modrinth.com/data/BpwWFOVM/versions/EM7Su3PD/Bountiful-6.0.4%2B1.20.1-forge.jar
get kambrik-6.1.1.jar 37d0c2b03a1f3aacb30498d67c35adaca99dc9ecd30f66f383016f4cbc85be8e \
    https://cdn.modrinth.com/data/zfbCkvdZ/versions/er56DwLJ/Kambrik-6.1.1%2B1.20.1-forge.jar
get create-6.0.8.jar 6fbb910c367dbce8e4fc7e5bf64b6edd4de980906ed00af8e47e4af843c0d9b0 \
    https://cdn.modrinth.com/data/LNytGWDc/versions/8amzvn9x/create-1.20.1-6.0.8.jar
get curios-5.12.1.jar 9e902a43ba65907324a5bfc0d78098927cc791c477268be4a7602eda237b4ece \
    $curse/curios-309927/6238756/curios-309927-6238756.jar
get jei-15.20.0.106.jar e3d8f2c4028fa431368d42bde25b92b2210bddd2e1fb59a932d0c2cc62dd3587 \
    https://maven.blamejared.com/mezz/jei/jei-1.20.1-forge/15.20.0.106/jei-1.20.1-forge-15.20.0.106.jar

# These are only used by the journal, the book of factions and the shynkar. They come from the Vatra pack itself: its folder is VATRA_PACK, or beside this one.
pack=${VATRA_PACK:-../vatra/minecraft}
from_pack() { # name here, SHA-256, start of its name in the pack's mods folder
    for jar in "$pack"/mods/"$3"*.jar; do
        if echo "$2  $jar" | sha256sum --check --status 2>/dev/null; then
            cp "$jar" "libs/$1"
            echo "$1: copied from the pack"
            return
        fi
    done
    echo "$1: not found in $pack/mods; set VATRA_PACK to the pack's folder" >&2
    exit 1
}

from_pack ftbquests-2001.4.22.jar 9ea9d159a78a2724cfe0457b024680fdb52a2126eff9cfa5280a30578f647a68 'ftb-quests-forge-'
from_pack ftblibrary-2001.2.13.jar 41810281b65336265cae2c88412022d02f2f0a3f28c66a06173d86f98acf14a7 'ftb-library-forge-'
from_pack architectury-9.2.14.jar 218b471d0b8a1f6cda14cfc1beb9eeb0df54304500acc6c5613d9b88ec65d9af 'architectury-'
from_pack customnpcs-1.20.1.jar d1e7ac5d82bd50f89cef0b2ca512bad412ccafbe6d87430669971a71e35659ba 'CustomNPCs-'
from_pack recruits-1.15.2.jar 4b53c1b752e886ba10985aad2df30d668971810230eb77867e07428a21d1af7f 'recruits-'
from_pack drinkbeer-1.0.5.jar 9daf9a45b30dca5a8bb09f975d73638304dd61b81b49c8f31dd3d7c138826c5d 'drinkbeer-refill-'
from_pack xaerominimap-26.6.0.jar 9b39cd06094d7631c8614d172d0ba8399c71c981530af417f12a7909fcb855bd 'xaerominimap-forge-'
from_pack xaeroworldmap-1.47.0.jar 88c6d844163c95a94d92bc6d87d9011cc840bd6207c3099a81b113d4450a3f6b 'xaeroworldmap-forge-'
from_pack reactivemusic-0.3.0.jar 6c6d8d8cc721c136fb48a195064d8214a0dcb8319778b0c71dae2da0bc36f12d 'reactivemusic-'
from_pack corpse-1.0.20.jar 552237475b031dea2294ab1b5a8300b718eb1e4b0cb2e5b1731618a768cdd7df 'corpse-forge-'
from_pack iceandfire-2.1.13.jar 2b80245fc9b7d6fdc61d71f9892f4c6114eb7f303f65634845aaab25f84d1e82 'iceandfire-2.1.13'
from_pack citadel-2.6.1.jar 8ceb5eb471c6feb899c02a9d560917dcc460cd0cb0d6b77d3237889cffb7e1d9 'citadel-2.6.1'

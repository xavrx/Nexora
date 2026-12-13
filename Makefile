# Nexora Nintendo 3DS CIA build
.SUFFIXES:

ifeq ($(strip $(DEVKITPRO)),)
$(error "Please set DEVKITPRO in your environment.")
endif

ifeq ($(strip $(DEVKITARM)),)
$(error "Please set DEVKITARM in your environment.")
endif

TOPDIR ?= $(CURDIR)
include $(DEVKITPRO)/3ds_rules

TARGET := Nexora
BUILD := build
SOURCES := source
DATA :=
INCLUDES :=

APP_TITLE := Nexora
APP_DESCRIPTION := Nexora experience platform
APP_AUTHOR := Xavrx
ICON := icon.png

ARCH := -march=armv6k -mtune=mpcore -mfloat-abi=hard -mtp=soft
CFLAGS := -g -Wall -O2 -mword-relocations -ffunction-sections $(ARCH)
CFLAGS += -D__3DS__
CXXFLAGS := $(CFLAGS) -fno-rtti -fno-exceptions -std=gnu++11
ASFLAGS := -g $(ARCH)
LDFLAGS = -specs=3dsx.specs -g $(ARCH) -Wl,-Map,$(notdir $*).map
LIBS := -lctru
LIBDIRS := $(CTRULIB)

.PHONY: all clean
all: $(TARGET).elf

clean:
	@rm -rf $(BUILD) $(TARGET).elf $(TARGET).smdh

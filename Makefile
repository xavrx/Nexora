# Nexora Nintendo 3DS build rules
.SUFFIXES:

ifeq ($(strip $(DEVKITARM)),)
$(error "Please set DEVKITARM in your environment. export DEVKITARM=<path to>devkitARM")
endif

TOPDIR ?= $(CURDIR)
include $(DEVKITARM)/3ds_rules

TARGET := Nexora
BUILD := build
SOURCES := source
DATA :=
INCLUDES :=
APP_TITLE := Nexora
APP_DESCRIPTION := Nexora experience platform
APP_AUTHOR := Xavrx
ICON := icon.png

# Avoid -mtp=soft: current devkitARM forwards it to ld as an emulation option.
ARCH := -march=armv6k -mtune=mpcore -mfloat-abi=hard
CFLAGS := -g -Wall -O2 -mword-relocations -ffunction-sections $(ARCH)
CFLAGS += -D__3DS__
CXXFLAGS := $(CFLAGS) -fno-rtti -fno-exceptions -std=gnu++11
ASFLAGS := -g $(ARCH)
LDFLAGS = -specs=3dsx.specs -g $(ARCH) -Wl,-Map,$(notdir $*.map)
LIBS := -lctru -lm
LIBDIRS := $(CTRULIB)

# This compact Makefile does not include the full template rules that
# normally derive LIBPATHS and INCLUDE from LIBDIRS.
INCLUDE := -I$(CTRULIB)/include
LIBPATHS := -L$(CTRULIB)/lib
CFLAGS += $(INCLUDE)

# Link through the ARM GCC driver so -specs and architecture flags are handled correctly.
LD := $(CC)

# The 3DS rules produce an ELF plus an internal 3DSX intermediate.
# Only the CIA is published by the GitHub Actions workflow.
.PHONY: all clean
all: $(TARGET).3dsx

clean:
	@rm -rf $(BUILD) $(TARGET).3dsx $(TARGET).elf $(TARGET).smdh

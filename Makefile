ifeq ($(strip $(DEVKITPRO)),)
$(error "DEVKITPRO is not set. Install devkitPro.")
endif

include $(DEVKITPRO)/devkitARM/base_rules

TARGET := Nexora
BUILD := build
SOURCES := source
INCLUDES :=

ARCH := -march=armv6k -mtune=mpcore -mfloat-abi=hard -mtp=soft
CFLAGS := -g -Wall -O2 -mword-relocations -ffunction-sections $(ARCH)
CFLAGS += $(INCLUDE) -DARM11 -D_3DS
CXXFLAGS := $(CFLAGS) -fno-rtti -fno-exceptions
LDFLAGS := -specs=3dsx.specs -g $(ARCH) -Wl,-Map,$(notdir $*.map)

LIBS := -lctru
LIBDIRS := $(LIBCTRU)

.PHONY: all clean
all: $(TARGET).3dsx

include $(DEVKITPRO)/3ds_rules

clean:
	@rm -fr $(BUILD) $(TARGET).3dsx $(TARGET).elf

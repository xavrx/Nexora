#include "obby.h"
#include <assert.h>
#include <stdio.h>
static const ObbyPlatform platforms[]={{2,4,8}};
static const ObbyMarker markers[]={{3,11,OBBY_MARKER_COIN},{4,11,OBBY_MARKER_CHECKPOINT},{5,11,OBBY_MARKER_HAZARD}};
static ObbyLevel level_make(void){ObbyLevel l={platforms,1,markers,3,2,11,6,11};return l;}
static void test_validation(void){ObbyLevel l=level_make();assert(obby_validate_level(&l)==OBBY_RESULT_OK);l.start_x=0;assert(obby_validate_level(&l)==OBBY_RESULT_INVALID_LEVEL);assert(obby_validate_level(NULL)==OBBY_RESULT_INVALID_ARGUMENT);}
static void test_move_bounds(void){ObbyLevel l=level_make();ObbyState s;assert(obby_init(&s,&l)==OBBY_RESULT_OK);assert(obby_step(&s,&l,(ObbyInput){1,false})==OBBY_RESULT_OK);assert(s.x==3);s.x=38;assert(obby_step(&s,&l,(ObbyInput){1,false})==OBBY_RESULT_OK);assert(s.x==38);}
static void test_jump_landing(void){ObbyLevel l=level_make();ObbyState s;assert(obby_init(&s,&l)==OBBY_RESULT_OK);s.x=2;s.y=6;s.velocity_y=0;s.grounded=false;assert(obby_step(&s,&l,(ObbyInput){0,false})==OBBY_RESULT_OK);assert(s.y==7&&s.grounded);assert(obby_step(&s,&l,(ObbyInput){0,true})==OBBY_RESULT_OK);assert(s.y==6&&!s.grounded&&s.velocity_y==-28);}
static void test_coin_once(void){ObbyLevel l=level_make();ObbyState s;assert(obby_init(&s,&l)==OBBY_RESULT_OK);assert(obby_step(&s,&l,(ObbyInput){1,false})==OBBY_RESULT_OK);assert(s.score==10);assert(obby_step(&s,&l,(ObbyInput){0,false})==OBBY_RESULT_OK);assert(s.score==10);}
static void test_checkpoint_hazard_respawn(void){ObbyLevel l=level_make();ObbyState s;assert(obby_init(&s,&l)==OBBY_RESULT_OK);assert(obby_step(&s,&l,(ObbyInput){1,false})==OBBY_RESULT_OK);assert(s.score==10);assert(obby_step(&s,&l,(ObbyInput){1,false})==OBBY_RESULT_OK);assert(s.checkpoint_x==4&&s.reached_checkpoints);assert(obby_step(&s,&l,(ObbyInput){1,false})==OBBY_RESULT_OK);assert(s.failed);assert(obby_respawn(&s)==OBBY_RESULT_OK);assert(!s.failed&&s.x==4&&s.y==11);}
static void test_goal(void){ObbyLevel l=level_make();ObbyState s;assert(obby_init(&s,&l)==OBBY_RESULT_OK);s.x=5;s.y=11;s.grounded=true;l.markers=NULL;l.marker_count=0;assert(obby_step(&s,&l,(ObbyInput){1,false})==OBBY_RESULT_OK);assert(s.completed);}
int main(void){test_validation();test_move_bounds();test_jump_landing();test_coin_once();test_checkpoint_hazard_respawn();test_goal();puts("Nexora Obby: all tests passed");return 0;}

#include "obby.h"
static bool in_grid(int16_t x,int16_t y){return x>=OBBY_GRID_MIN&&x<=OBBY_GRID_MAX_X&&y>=OBBY_GRID_MIN&&y<=OBBY_GRID_MAX_Y;}
static int16_t clamp_x(int16_t x){if(x<OBBY_GRID_MIN)return OBBY_GRID_MIN;if(x>OBBY_GRID_MAX_X)return OBBY_GRID_MAX_X;return x;}
static int16_t clamp_y(int16_t y){if(y<OBBY_GRID_MIN)return OBBY_GRID_MIN;if(y>OBBY_GRID_MAX_Y)return OBBY_GRID_MAX_Y;return y;}
ObbyResult obby_validate_level(const ObbyLevel *l){
 size_t i;if(!l)return OBBY_RESULT_INVALID_ARGUMENT;
 if(l->platform_count>OBBY_MAX_PLATFORMS||l->marker_count>OBBY_MAX_MARKERS)return OBBY_RESULT_INVALID_LEVEL;
 if((l->platform_count&&!l->platforms)||(l->marker_count&&!l->markers))return OBBY_RESULT_INVALID_LEVEL;
 if(!in_grid(l->start_x,l->start_y)||!in_grid(l->goal_x,l->goal_y))return OBBY_RESULT_INVALID_LEVEL;
 for(i=0;i<l->platform_count;i++){const ObbyPlatform*p=&l->platforms[i];if(p->x_min<1||p->x_max>38||p->x_min>p->x_max||p->y<2||p->y>12)return OBBY_RESULT_INVALID_LEVEL;}
 for(i=0;i<l->marker_count;i++){const ObbyMarker*m=&l->markers[i];if(!in_grid(m->x,m->y)||(m->type!=OBBY_MARKER_COIN&&m->type!=OBBY_MARKER_HAZARD&&m->type!=OBBY_MARKER_CHECKPOINT))return OBBY_RESULT_INVALID_LEVEL;}
 return OBBY_RESULT_OK;
}
ObbyResult obby_init(ObbyState*s,const ObbyLevel*l){
 ObbyResult r;if(!s)return OBBY_RESULT_INVALID_ARGUMENT;r=obby_validate_level(l);if(r!=OBBY_RESULT_OK)return r;
 *s=(ObbyState){0};s->x=l->start_x;s->y=l->start_y;s->checkpoint_x=l->start_x;s->checkpoint_y=l->start_y;s->grounded=(l->start_y==OBBY_FLOOR_Y);return OBBY_RESULT_OK;
}
static bool lands(const ObbyLevel*l,int16_t x,int16_t old_y,int16_t next_y){
 size_t i;for(i=0;i<l->platform_count;i++){const ObbyPlatform*p=&l->platforms[i];if(x>=p->x_min&&x<=p->x_max&&old_y<p->y&&next_y>=p->y-1)return true;}return false;
}
static void process_markers(ObbyState*s,const ObbyLevel*l){
 size_t i;for(i=0;i<l->marker_count;i++){uint32_t bit=(uint32_t)1u<<i;const ObbyMarker*m=&l->markers[i];
 if((s->collected_markers&bit)||m->x!=s->x||m->y!=s->y)continue;
 if(m->type==OBBY_MARKER_COIN){s->collected_markers|=bit;if(s->score<=UINT32_MAX-OBBY_POINTS_PER_COIN)s->score+=OBBY_POINTS_PER_COIN;}
 else if(m->type==OBBY_MARKER_HAZARD){s->failed=true;return;}
 else if(m->type==OBBY_MARKER_CHECKPOINT){s->collected_markers|=bit;s->reached_checkpoints|=bit;s->checkpoint_x=m->x;s->checkpoint_y=m->y;}
 }}
ObbyResult obby_step(ObbyState*s,const ObbyLevel*l,ObbyInput in){
 ObbyResult r;int16_t old_y,next_y;if(!s)return OBBY_RESULT_INVALID_ARGUMENT;r=obby_validate_level(l);if(r!=OBBY_RESULT_OK)return r;
 if(s->completed||s->failed)return OBBY_RESULT_OK;
 if(in.horizontal < -1)in.horizontal=-1;if(in.horizontal>1)in.horizontal=1;
 s->x=clamp_x((int16_t)(s->x+in.horizontal));
 if(in.jump_pressed&&s->grounded){s->velocity_y=-32;s->grounded=false;}
 if(s->velocity_y<25){s->velocity_y=(int16_t)(s->velocity_y+4);if(s->velocity_y>25)s->velocity_y=25;}
 old_y=s->y;next_y=old_y;if(s->velocity_y>0)next_y++;else if(s->velocity_y<0)next_y--;
 s->y=clamp_y(next_y);s->grounded=false;
 if(s->velocity_y>=0){if(lands(l,s->x,old_y,s->y)){s->y=(int16_t)(s->y-1);s->velocity_y=0;s->grounded=true;}
 if(s->y>=OBBY_FLOOR_Y){s->y=OBBY_FLOOR_Y;s->velocity_y=0;s->grounded=true;}}
 process_markers(s,l);if(!s->failed&&s->x==l->goal_x&&s->y==l->goal_y&&s->grounded)s->completed=true;return OBBY_RESULT_OK;
}
ObbyResult obby_respawn(ObbyState*s){
 if(!s)return OBBY_RESULT_INVALID_ARGUMENT;if(!s->failed)return OBBY_RESULT_OK;
 s->x=s->checkpoint_x;s->y=s->checkpoint_y;s->velocity_y=0;s->grounded=(s->y==OBBY_FLOOR_Y);s->failed=false;s->completed=false;return OBBY_RESULT_OK;
}

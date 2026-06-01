#!/bin/bash

PROFILE=${1:-mixed}
USERS=${2:-50}
DURATION=${3:-60}
RAMP=${4:-10}

echo "============================================"
echo "Tech Store Recommendation Benchmark"
echo "============================================"
echo "Profile:    $PROFILE"
echo "Users:      $USERS"
echo "Duration:   ${DURATION}s"
echo "Ramp:       ${RAMP}s"
echo "============================================"

mvn gatling:test \
  -Dgatling.simulationClass=simulations.RecommendationBenchmark \
  -DbaseUrl=http://localhost:8085 \
  -Dprofile=$PROFILE \
  -Dusers=$USERS \
  -Dduration=$DURATION \
  -Dramp=$RAMP \
  -DmaxUserId=5010 \
  -DmaxProductId=3005 \
  -DminProductId=6
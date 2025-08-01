#!/bin/bash

export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export PATH=$JAVA_HOME/bin:$PATH

mvn clean install

./cleansup.sh 

java -jar target/fix-market-data-poc-1.0.0-SNAPSHOT.jar --spring.profiles.active=subscriber
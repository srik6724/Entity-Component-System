package com.zephai.ecs;

import com.artemis.Component;

public class Spawner extends Component {

    public float interval;
    public int burst = 1;
    public int totalSpawned;

    public Spawner() {}
}

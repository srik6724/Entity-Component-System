package com.zephai.ecs;

import com.artemis.Component;

// A component that marks an entity for automatic deletion after a set duration.
// Attach it to any entity and TimedLifeSystem will handle the rest.
public class TimedLife extends Component {

    public float remaining; // seconds left before this entity is deleted

    public TimedLife() {} // Artemis requires a public no-arg constructor
}

export const MODEL_PATHS = {
  vehicles: {
    forklift: '/models/vehicles/forklift.glb',
    palletrobot: '/models/vehicles/palletrobot.glb',
    reachlift: '/models/vehicles/reachlift.glb',
    worker: '/models/vehicles/worker.glb',
  },
  environment: {
    building: '/models/environment/building.glb',
    shelf: '/models/environment/shelf.glb',
    lightFixture: '/models/environment/light-fixture.glb',
    sunoko: '/models/environment/sunoko.glb',
  },
  items: {
    cardboardA: '/models/items/cardboard-a.glb',
    cardboardB: '/models/items/cardboard-b.glb',
    cardboardC: '/models/items/cardboard-c.glb',
    pallet: '/models/items/pallet.glb',
    plasticBoxA: '/models/items/plastic-box-a.glb',
    plasticBoxB: '/models/items/plastic-box-b.glb',
    trolley: '/models/items/trolley.glb',
  },
} as const;

export type VehicleModelType = keyof typeof MODEL_PATHS.vehicles;
export type EnvironmentModelType = keyof typeof MODEL_PATHS.environment;
export type ItemModelType = keyof typeof MODEL_PATHS.items;

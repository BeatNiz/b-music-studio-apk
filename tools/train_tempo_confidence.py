"""Train the small on-device pulse confidence gate on reproducible synthetic onset grids."""
import numpy as np

def dataset(seed, pairs):
    rng = np.random.default_rng(seed)
    rows, labels = [], []
    for _ in range(pairs):
        period = rng.uniform(26, 150)
        origin = rng.uniform(0, period)
        beats = np.arange(origin, 600, period)
        if len(beats) < 4:
            continue
        for stable in (False, True):
            jitter = rng.uniform(.003, .034) if stable else rng.uniform(.12, .48)
            times = beats + rng.normal(0, jitter * period, len(beats))
            weights = rng.uniform(.6, 1, len(beats))
            extras = rng.random(len(beats)) < rng.uniform(.1, 1)
            times = np.r_[times, beats[extras] + period * .5]
            weights = np.r_[weights, rng.uniform(.06, 1.0, extras.sum())]
            bins = (np.rint(times * 48 / period).astype(int)) % 48
            hist = np.bincount(bins, weights=weights, minlength=48)
            smooth = hist + .75*(np.roll(hist,1)+np.roll(hist,-1)) + .35*(np.roll(hist,2)+np.roll(hist,-2))
            phase = smooth.argmax() * period / 48
            idx = np.rint((times-phase)/period)
            match = np.abs(times-phase-idx*period) <= min(4, period*.1)
            expected = 1 + np.ptp(times)/period
            rows.append([smooth.max()/weights.sum(), len(np.unique(idx[match]))/expected,
                         weights[match].sum()/weights.sum()])
            labels.append(int(stable))
    return np.array(rows), np.array(labels)

def train():
    x,y=dataset(7103,2500)
    center,scale=x.mean(axis=0),x.std(axis=0)
    design=np.column_stack((np.ones(len(y)),(x-center)/scale))
    w=np.zeros(4)
    for _ in range(600):
        probability=1/(1+np.exp(-design@w))
        w-=.2*(design.T@(probability-y)/len(y)+.001*np.r_[0,w[1:]])
    coef=w[1:]/scale
    bias=w[0]-center@coef
    x,y=dataset(191,500)
    print("logit coefficients", bias,coef)
    predicted=bias+x@coef>=0
    print("held-out synthetic grids",len(y),"accuracy",(predicted==y).mean())
if __name__=="__main__":
    train()


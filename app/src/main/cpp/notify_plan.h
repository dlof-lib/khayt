// Decides the order of a batch of notices and which of them may make a sound.
#pragma once
#include <algorithm>
#include <numeric>
#include <vector>

namespace khayt {

// Kinds, most urgent first. New posts never make a sound.
enum Kind { MENTION = 0, REQUEST = 1, SOCIAL = 2, POST = 3 };

// True between from and to, also across midnight. Equal hours mean no quiet time.
inline bool quiet(int hour, int from, int to) {
    if (from == to) return false;
    return from < to ? hour >= from && hour < to : hour >= from || hour < to;
}

// One value per notice, most urgent first: its place in the input * 2, plus 1 when it may sound.
inline std::vector<int> plan(const std::vector<int> &kinds, int hour, int from, int to, int maxLoud) {
    std::vector<int> order(kinds.size());
    std::iota(order.begin(), order.end(), 0);
    std::stable_sort(order.begin(), order.end(), [&](int a, int b) { return kinds[a] < kinds[b]; });
    const bool silent = quiet(hour, from, to);
    int loud = 0;
    for (int &slot : order) {
        const bool sound = !silent && kinds[slot] != POST && loud < maxLoud;
        if (sound) loud++;
        slot = slot * 2 + (sound ? 1 : 0);
    }
    return order;
}

}  // namespace khayt
